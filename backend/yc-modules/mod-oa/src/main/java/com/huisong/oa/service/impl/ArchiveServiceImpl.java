package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaArchive;
import com.huisong.oa.entity.OaArchiveBorrow;
import com.huisong.oa.entity.OaArchiveItem;
import com.huisong.oa.mapper.OaArchiveBorrowMapper;
import com.huisong.oa.mapper.OaArchiveItemMapper;
import com.huisong.oa.mapper.OaArchiveMapper;
import com.huisong.oa.service.ArchiveService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 档案服务实现。
 *
 * <p>借阅规则：只有「在库」的案卷能借；同一案卷同时只能有一条未归还的借阅记录。
 * 销毁前必须确认无在借。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class ArchiveServiceImpl implements ArchiveService {

    private static final int ST_IN_STORE = 1;
    private static final int ST_DESTROYED = 0;

    private final OaArchiveMapper arcMapper;
    private final OaArchiveItemMapper itemMapper;
    private final OaArchiveBorrowMapper borrowMapper;

    public ArchiveServiceImpl(OaArchiveMapper arcMapper, OaArchiveItemMapper itemMapper,
                              OaArchiveBorrowMapper borrowMapper) {
        this.arcMapper = arcMapper;
        this.itemMapper = itemMapper;
        this.borrowMapper = borrowMapper;
    }

    @Override
    public PageResult<OaArchive> page(String title, String category, Integer year, Integer status,
                                      int pageNum, int pageSize) {
        LambdaQueryWrapper<OaArchive> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(title)) {
            w.and(x -> x.like(OaArchive::getTitle, title).or().like(OaArchive::getArchiveNo, title));
        }
        if (StringUtils.hasText(category)) {
            w.eq(OaArchive::getCategory, category);
        }
        if (year != null) {
            w.eq(OaArchive::getYear, year);
        }
        if (status != null) {
            w.eq(OaArchive::getStatus, status);
        }
        w.orderByDesc(OaArchive::getYear).orderByAsc(OaArchive::getArchiveNo);
        Page<OaArchive> p = arcMapper.selectPage(new Page<>(pageNum, pageSize), w);

        // 标记是否有在借
        List<Long> ids = p.getRecords().stream().map(OaArchive::getId).collect(Collectors.toList());
        if (!ids.isEmpty()) {
            Map<Long, Long> onLoan = borrowMapper.selectList(new LambdaQueryWrapper<OaArchiveBorrow>()
                            .in(OaArchiveBorrow::getArchiveId, ids)
                            .eq(OaArchiveBorrow::getStatus, 0))
                    .stream().collect(Collectors.groupingBy(OaArchiveBorrow::getArchiveId, Collectors.counting()));
            for (OaArchive a : p.getRecords()) {
                a.setBorrowed(onLoan.getOrDefault(a.getId(), 0L).intValue());
            }
        }
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public OaArchive detail(Long id) {
        return mustGet(id);
    }

    @Override
    public List<OaArchiveItem> items(Long archiveId) {
        return itemMapper.selectList(new LambdaQueryWrapper<OaArchiveItem>()
                .eq(OaArchiveItem::getArchiveId, archiveId)
                .orderByAsc(OaArchiveItem::getItemNo));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaArchive archive, List<OaArchiveItem> items, Long operatorId) {
        if (!StringUtils.hasText(archive.getTitle())) {
            throw new BizException(400, "题名不能为空");
        }
        int year = archive.getYear() == null ? LocalDate.now().getYear() : archive.getYear();
        archive.setYear(year);
        archive.setCategory(StringUtils.hasText(archive.getCategory()) ? archive.getCategory() : "WS");
        archive.setKeepPeriod(StringUtils.hasText(archive.getKeepPeriod()) ? archive.getKeepPeriod() : "D10");
        archive.setSecrecy(StringUtils.hasText(archive.getSecrecy()) ? archive.getSecrecy() : "PUBLIC");

        Long id;
        if (archive.getId() == null) {
            archive.setArchiveNo(nextNo(archive.getCategory(), year));
            archive.setStatus(ST_IN_STORE);
            archive.setItemCount(items == null ? 0 : items.size());
            archive.setCreateBy(operatorId);
            archive.setCreateTime(LocalDateTime.now());
            archive.setUpdateTime(LocalDateTime.now());
            archive.setTenantId(0L);
            arcMapper.insert(archive);
            id = archive.getId();
        } else {
            mustGet(archive.getId());
            OaArchive upd = new OaArchive();
            upd.setId(archive.getId());
            upd.setTitle(archive.getTitle());
            upd.setCategory(archive.getCategory());
            upd.setYear(year);
            upd.setKeepPeriod(archive.getKeepPeriod());
            upd.setSecrecy(archive.getSecrecy());
            upd.setLocation(archive.getLocation());
            upd.setRemark(archive.getRemark());
            upd.setKeeperId(archive.getKeeperId());
            upd.setDeptId(archive.getDeptId());
            upd.setItemCount(items == null ? archive.getItemCount() : items.size());
            upd.setUpdateTime(LocalDateTime.now());
            arcMapper.updateById(upd);
            id = archive.getId();
        }
        if (items != null) {
            itemMapper.delete(new LambdaQueryWrapper<OaArchiveItem>()
                    .eq(OaArchiveItem::getArchiveId, id));
            int no = 1;
            for (OaArchiveItem it : items) {
                OaArchiveItem row = new OaArchiveItem();
                row.setArchiveId(id);
                row.setItemNo(no++);
                row.setTitle(it.getTitle());
                row.setDocDate(it.getDocDate());
                row.setPageCount(it.getPageCount());
                row.setAttachUrl(it.getAttachUrl());
                itemMapper.insert(row);
            }
        }
        return id;
    }

    @Override
    public void remove(Long id) {
        OaArchive a = mustGet(id);
        if (hasActiveBorrow(id)) {
            throw new BizException(409, "该案卷有未归还的借阅记录，不能删除");
        }
        arcMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<OaArchiveItem>()
                .eq(OaArchiveItem::getArchiveId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long borrow(Long archiveId, Integer days, String reason, Long operatorId) {
        OaArchive a = mustGet(archiveId);
        if (!Integer.valueOf(ST_IN_STORE).equals(a.getStatus())) {
            throw new BizException(409, "该案卷不在库，不能借阅");
        }
        if (hasActiveBorrow(archiveId)) {
            throw new BizException(409, "该案卷已被借出，请等归还后再借");
        }
        int d = days == null || days <= 0 ? 30 : days;
        OaArchiveBorrow b = new OaArchiveBorrow();
        b.setArchiveId(archiveId);
        b.setBorrowerId(operatorId);
        b.setBorrowDate(LocalDate.now());
        b.setDueDate(LocalDate.now().plusDays(d));
        b.setReason(reason);
        b.setStatus(0);
        b.setTenantId(0L);
        b.setCreateTime(LocalDateTime.now());
        borrowMapper.insert(b);
        return b.getId();
    }

    @Override
    public void returnBack(Long borrowId, Long operatorId) {
        OaArchiveBorrow b = borrowMapper.selectById(borrowId);
        if (b == null) {
            throw new BizException(404, "借阅记录不存在");
        }
        if (!Integer.valueOf(0).equals(b.getStatus()) && !Integer.valueOf(2).equals(b.getStatus())) {
            throw new BizException(409, "该记录已归还");
        }
        OaArchiveBorrow upd = new OaArchiveBorrow();
        upd.setId(borrowId);
        upd.setReturnDate(LocalDate.now());
        upd.setStatus(1);
        borrowMapper.updateById(upd);
    }

    @Override
    public List<OaArchiveBorrow> borrows(Long archiveId, Long borrowerId, Integer status) {
        LambdaQueryWrapper<OaArchiveBorrow> w = new LambdaQueryWrapper<>();
        if (archiveId != null) {
            w.eq(OaArchiveBorrow::getArchiveId, archiveId);
        }
        if (borrowerId != null) {
            w.eq(OaArchiveBorrow::getBorrowerId, borrowerId);
        }
        if (status != null) {
            w.eq(OaArchiveBorrow::getStatus, status);
        }
        w.orderByDesc(OaArchiveBorrow::getBorrowDate);
        List<OaArchiveBorrow> list = borrowMapper.selectList(w);
        // 补案卷标题，前端不用再查一次
        if (!list.isEmpty()) {
            List<Long> ids = list.stream().map(OaArchiveBorrow::getArchiveId).distinct().collect(Collectors.toList());
            Map<Long, OaArchive> map = arcMapper.selectBatchIds(ids).stream()
                    .collect(Collectors.toMap(OaArchive::getId, x -> x));
            for (OaArchiveBorrow b : list) {
                OaArchive a = map.get(b.getArchiveId());
                if (a != null) {
                    b.setArchiveTitle(a.getTitle());
                    b.setArchiveNo(a.getArchiveNo());
                }
            }
        }
        return list;
    }

    @Override
    public List<OaArchiveBorrow> overdueBorrows() {
        List<OaArchiveBorrow> list = borrowMapper.selectList(new LambdaQueryWrapper<OaArchiveBorrow>()
                .in(OaArchiveBorrow::getStatus, 0, 2)
                .lt(OaArchiveBorrow::getDueDate, LocalDate.now()));
        for (OaArchiveBorrow b : list) {
            b.setStatus(2);
        }
        return list;
    }

    @Override
    public void destroy(Long id, String reason, Long operatorId) {
        OaArchive a = mustGet(id);
        if (hasActiveBorrow(id)) {
            throw new BizException(409, "该案卷有未归还的借阅记录，不能销毁");
        }
        OaArchive upd = new OaArchive();
        upd.setId(id);
        upd.setStatus(ST_DESTROYED);
        upd.setRemark((StringUtils.hasText(a.getRemark()) ? a.getRemark() + "；" : "")
                + "销毁：" + (StringUtils.hasText(reason) ? reason : "无说明"));
        upd.setUpdateTime(LocalDateTime.now());
        arcMapper.updateById(upd);
    }

    // ---------- 内部 ----------

    private boolean hasActiveBorrow(Long archiveId) {
        Long c = borrowMapper.selectCount(new LambdaQueryWrapper<OaArchiveBorrow>()
                .eq(OaArchiveBorrow::getArchiveId, archiveId)
                .eq(OaArchiveBorrow::getStatus, 0));
        return c != null && c > 0;
    }

    private OaArchive mustGet(Long id) {
        OaArchive a = arcMapper.selectById(id);
        if (a == null) {
            throw new BizException(404, "案卷不存在");
        }
        return a;
    }

    private String nextNo(String category, int year) {
        String prefix = year + "-" + category + "-";
        Long n = arcMapper.selectCount(new LambdaQueryWrapper<OaArchive>()
                .likeRight(OaArchive::getArchiveNo, prefix));
        return prefix + String.format("%04d", (n == null ? 0 : n) + 1);
    }
}

package com.huisong.oa.dto;

import com.huisong.oa.entity.OaArchive;
import com.huisong.oa.entity.OaArchiveItem;

import java.util.List;

/**
 * 归档提交表单：案卷 + 卷内文件。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public class ArchiveForm {

    private OaArchive archive;
    private List<OaArchiveItem> items;

    public OaArchive getArchive() { return archive; }
    public void setArchive(OaArchive archive) { this.archive = archive; }
    public List<OaArchiveItem> getItems() { return items; }
    public void setItems(List<OaArchiveItem> items) { this.items = items; }
}

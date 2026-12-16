package com.huisong.oa.service;

import com.huisong.common.exception.BizException;
import com.huisong.oa.dto.SealSignCmd;
import com.huisong.oa.dto.SealVerifyResult;
import com.huisong.oa.entity.OaSeal;
import com.huisong.oa.mapper.OaSealMapper;
import com.huisong.oa.service.impl.SealServiceImpl;
import com.huisong.oa.util.SealHash;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 电子签章业务单测（mock mapper，不连库）。
 *
 * 覆盖：发起、签署写入摘要、验签一致/不一致、不存在 404。
 *
 * @author 小林
 * @since 2026-10-07
 */
class SealServiceImplTest {

    private OaSealMapper sealMapper;
    private SealServiceImpl service;

    private static final String DIGEST = SealHash.sha256Hex("contract-v1");

    @BeforeEach
    void setUp() {
        sealMapper = Mockito.mock(OaSealMapper.class);
        service = new SealServiceImpl(sealMapper);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    @Test
    @DisplayName("发起签章：状态置待签署、发起人落当前登录人、入库")
    void initiate_ok() {
        loginAs(7L);
        OaSeal seal = new OaSeal();
        seal.setBizNo("HT202610-0001");
        seal.setContractAttachmentId(100L);

        service.initiate(seal);

        assertEquals(0, seal.getStatus());
        assertEquals(7L, seal.getInitiatorId());
        verify(sealMapper).insert(seal);
    }

    @Test
    @DisplayName("发起签章：业务单号为空 → 400")
    void initiate_blankBizNo() {
        OaSeal seal = new OaSeal();
        BizException ex = assertThrows(BizException.class, () -> service.initiate(seal));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("签署：写入签署方/摘要/时间戳，状态转已签署")
    void sign_writesDigestAndStatus() {
        OaSeal db = new OaSeal();
        db.setId(11L);
        db.setStatus(0);
        when(sealMapper.selectById(11L)).thenReturn(db);

        SealSignCmd cmd = new SealSignCmd();
        cmd.setSigner("法务-张三");
        cmd.setSealSha256(DIGEST);

        service.sign(11L, cmd);

        assertEquals(1, db.getStatus());
        assertEquals("法务-张三", db.getSigner());
        assertEquals(DIGEST, db.getSealSha256());
        assertNotNull(db.getSignTime());
        verify(sealMapper).updateById(db);
    }

    @Test
    @DisplayName("签署：摘要为空 → 400，不写库")
    void sign_blankDigest() {
        OaSeal db = new OaSeal();
        db.setId(12L);
        db.setStatus(0);
        when(sealMapper.selectById(12L)).thenReturn(db);

        SealSignCmd cmd = new SealSignCmd();
        cmd.setSigner("法务-张三");

        BizException ex = assertThrows(BizException.class, () -> service.sign(12L, cmd));
        assertEquals(400, ex.getCode());
        Mockito.verify(sealMapper, Mockito.never()).updateById(any(OaSeal.class));
    }

    @Test
    @DisplayName("验签一致：传入摘要与库内一致 → matched=true")
    void verify_consistent() {
        OaSeal db = new OaSeal();
        db.setId(21L);
        db.setSealSha256(DIGEST);
        db.setStatus(1);
        when(sealMapper.selectById(21L)).thenReturn(db);

        SealVerifyResult result = service.verify(21L, DIGEST);

        assertTrue(result.isMatched());
        assertEquals(DIGEST, result.getExpected());
        assertEquals(DIGEST, result.getProvided());
    }

    @Test
    @DisplayName("验签不一致：传入摘要与库内不同 → matched=false")
    void verify_inconsistent() {
        OaSeal db = new OaSeal();
        db.setId(22L);
        db.setSealSha256(DIGEST);
        db.setStatus(1);
        when(sealMapper.selectById(22L)).thenReturn(db);

        SealVerifyResult result = service.verify(22L, SealHash.sha256Hex("contract-tampered"));

        assertFalse(result.isMatched());
        assertEquals(DIGEST, result.getExpected());
    }

    @Test
    @DisplayName("验签：未签署（库内摘要为空）→ matched=false")
    void verify_notSigned() {
        OaSeal db = new OaSeal();
        db.setId(23L);
        db.setStatus(0);
        when(sealMapper.selectById(23L)).thenReturn(db);

        assertFalse(service.verify(23L, DIGEST).isMatched());
    }

    @Test
    @DisplayName("详情：不存在 → 404")
    void getDetail_notFound() {
        when(sealMapper.selectById(99L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> service.getDetail(99L));
        assertEquals(404, ex.getCode());
    }
}

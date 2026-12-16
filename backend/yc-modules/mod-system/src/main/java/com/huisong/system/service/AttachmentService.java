package com.huisong.system.service;

import com.huisong.system.entity.SysAttachment;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 附件业务：上传、读取、按业务挂件查询。
 *
 * 下载由控制器流式返回，这里只负责定位文件与鉴权后的元数据。
 *
 * @author 老周
 * @since 2026-10-07
 */
public interface AttachmentService {

    /**
     * 取附件并校验「当前用户是否可读」；越权与不存在统一抛 404（不暴露资源存在性）。
     *
     * <p>规则（V1.1 安全收口）：
     * <ul>
     *   <li>上传人本人可读；</li>
     *   <li>超级管理员可读；</li>
     *   <li>其余一律 404 —— 修掉「登录后遍历 id 下载全公司附件」。</li>
     * </ul>
     * </p>
     */
    com.huisong.system.entity.SysAttachment requireReadable(Long id, Long userId, boolean admin);

    /**
     * 保存上传文件并落库。
     *
     * @param file    上传文件（非空；扩展名/大小受 {@code yc.upload.*} 约束）
     * @param bizType 业务类型，可空
     * @param bizId   业务主键，可空
     * @return 落库后的附件（含 id）
     */
    SysAttachment upload(MultipartFile file, String bizType, Long bizId);

    /** 按 id 取附件，不存在（或已逻辑删除）抛 404。 */
    SysAttachment requireById(Long id);

    /** 按 (bizType,bizId) 列出附件，按 id 升序。 */
    List<SysAttachment> listByBiz(String bizType, Long bizId);

    /** 读取附件内容为可流式返回的资源。 */
    Resource loadResource(SysAttachment attachment);
}

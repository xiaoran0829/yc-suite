package com.huisong.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 附件。
 *
 * 对应 yc_sys_attachment（M1 基线已建表）。{@link #filePath} 存相对上传根目录的相对路径，
 * 绝对路径 = {@code yc.upload.local-path} + filePath，换存储根时不动库。
 *
 * @author 老周
 * @since 2026-10-07
 */
@TableName("yc_sys_attachment")
public class SysAttachment implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 原始文件名（展示用） */
    private String fileName;

    /** 相对上传根目录的存储路径 */
    private String filePath;

    /** 字节大小 */
    private Long fileSize;

    private String mimeType;

    /** 业务类型，如 oa_apply / contract */
    private String bizType;

    /** 业务主键 */
    private Long bizId;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }
    public Long getBizId() { return bizId; }
    public void setBizId(Long bizId) { this.bizId = bizId; }
    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public Integer getDelFlag() { return delFlag; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
}

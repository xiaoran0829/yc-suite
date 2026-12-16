package com.huisong.oa.dto;

/**
 * 电子签章-签署入参。
 *
 * 演示级：签署方与签章文件 sha256 摘要由调用方给出（真实项目应由服务端对签署后的
 * 文件重算摘要，这里先打通闭环，摘要口径后续可收敛到服务端计算）。
 *
 * @author 小林
 * @since 2026-10-07
 */
public class SealSignCmd {

    /** 签署方（名称或用户标识） */
    private String signer;

    /** 签章文件 sha256 摘要（小写十六进制，64 位） */
    private String sealSha256;

    public String getSigner() {
        return signer;
    }

    public void setSigner(String signer) {
        this.signer = signer;
    }

    public String getSealSha256() {
        return sealSha256;
    }

    public void setSealSha256(String sealSha256) {
        this.sealSha256 = sealSha256;
    }
}

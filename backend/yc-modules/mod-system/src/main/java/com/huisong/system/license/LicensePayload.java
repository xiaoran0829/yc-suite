package com.huisong.system.license;

import java.util.List;

/**
 * license 载荷（签名覆盖的字段）。
 *
 * <p>签名串用固定顺序拼接（见 {@link #canonical()}），不依赖 JSON 字段顺序，
 * 换用任何 JSON 库都不会导致验签失败。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
public class LicensePayload {

    /** 授权协议版本，将来换格式时用它区分 */
    private String v = "yc1";
    private String customerId;
    private String customerName;
    /** community / pro / enterprise */
    private String edition;
    /** yyyy-MM-dd；空 = 永久 */
    private String expireAt;
    /** 最大用户数；0 = 不限 */
    private int maxUsers;
    /** 功能位：msg / export / workflow / crm / erp */
    private List<String> features;
    /** 绑定机器码；空 = 不绑定（仅限内部演示） */
    private String fingerprint;

    /** 规范化签名串：字段顺序固定，用 | 分隔 */
    public String canonical() {
        return String.join("|",
                n(v), n(customerId), n(customerName), n(edition), n(expireAt),
                String.valueOf(maxUsers),
                features == null ? "" : String.join(",", features),
                n(fingerprint));
    }

    private static String n(String s) {
        return s == null ? "" : s;
    }

    public String getV() { return v; }
    public void setV(String v) { this.v = v; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getEdition() { return edition; }
    public void setEdition(String edition) { this.edition = edition; }
    public String getExpireAt() { return expireAt; }
    public void setExpireAt(String expireAt) { this.expireAt = expireAt; }
    public int getMaxUsers() { return maxUsers; }
    public void setMaxUsers(int maxUsers) { this.maxUsers = maxUsers; }
    public List<String> getFeatures() { return features; }
    public void setFeatures(List<String> features) { this.features = features; }
    public String getFingerprint() { return fingerprint; }
    public void setFingerprint(String fingerprint) { this.fingerprint = fingerprint; }
}

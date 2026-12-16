package com.huisong.framework.datascope;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import org.springframework.util.StringUtils;

/**
 * 把数据权限片段注入 MyBatis-Plus 查询条件。
 *
 * <pre>
 * LambdaQueryWrapper&lt;CrmCustomer&gt; wrapper = new LambdaQueryWrapper&lt;&gt;();
 * // ... 业务条件
 * DataScopeHelper.apply(wrapper);   // 框架生成的片段，安全的
 * </pre>
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public final class DataScopeHelper {

    private DataScopeHelper() {
    }

    public static void apply(AbstractWrapper<?, ?, ?> wrapper) {
        if (wrapper == null) {
            return;
        }
        String sql = DataScopeContext.get();
        if (StringUtils.hasText(sql)) {
            wrapper.apply(sql);
        }
    }
}

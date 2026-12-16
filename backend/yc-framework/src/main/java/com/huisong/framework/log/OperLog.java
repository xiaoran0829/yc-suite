package com.huisong.framework.log;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解（放在 framework 层，任何业务模块都能标）。
 *
 * <p>切面实现见 mod-system 的 OperLogAspect：注解定义与技术设施分层，
 * 业务模块不需要依赖 mod-system。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperLog {

    /** 模块名，如「合同台账」 */
    String title();

    /** 业务类型：新增 / 修改 / 删除 / 提交审批 / 撤回 / 归档 */
    String businessType() default "修改";
}

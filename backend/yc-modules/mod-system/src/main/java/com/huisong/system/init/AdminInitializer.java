package com.huisong.system.init;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.system.entity.SysRole;
import com.huisong.system.entity.SysUser;
import com.huisong.system.entity.SysUserRole;
import com.huisong.system.mapper.SysRoleMapper;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.mapper.SysUserRoleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 首次启动初始化：库里没有任何用户时创建管理员。
 *
 * <p>安装包场景：客户装完就能登录，不用人工导 SQL。
 * 密码取环境变量 {@code YC_ADMIN_PWD}；没配则随机生成并打印到日志（只打印一次）。</p>
 *
 * <p>库里已有用户时什么都不做 —— 升级安装不会覆盖密码。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${yc.init.admin-password:}")
    private String adminPassword;

    public AdminInitializer(SysUserMapper userMapper, SysRoleMapper roleMapper,
                            SysUserRoleMapper userRoleMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            Long count = userMapper.selectCount(null);
            if (count != null && count > 0) {
                return;
            }
            String pwd = StringUtils.hasText(adminPassword) ? adminPassword : randomPwd();

            SysUser admin = new SysUser();
            admin.setUsername("admin");
            admin.setNickname("系统管理员");
            admin.setPassword(passwordEncoder.encode(pwd));
            admin.setStatus(1);
            admin.setDelFlag(0);
            admin.setCreateTime(LocalDateTime.now());
            userMapper.insert(admin);

            // 绑定内置管理员角色（role_key=admin），没有就创建一个
            SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getRoleKey, "admin").last("limit 1"));
            if (role == null) {
                role = new SysRole();
                role.setRoleName("超级管理员");
                role.setRoleKey("admin");
                role.setDataScope(1);
                role.setSort(1);
                role.setStatus(1);
                role.setDelFlag(0);
                role.setCreateTime(LocalDateTime.now());
                roleMapper.insert(role);
            }
            SysUserRole link = new SysUserRole();
            link.setUserId(admin.getId());
            link.setRoleId(role.getId());
            userRoleMapper.insert(link);

            log.warn("=====================================================");
            log.warn(" 首次启动：已创建管理员账号");
            log.warn("   账号：admin");
            log.warn("   密码：{}", pwd);
            log.warn(" 请登录后立即修改密码（用户管理 → 重置密码）");
            log.warn("=====================================================");
        } catch (Exception e) {
            log.error("管理员初始化失败（不影响启动，可手工建账号）：{}", e.getMessage());
        }
    }

    private String randomPwd() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder(12);
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        for (int i = 0; i < 12; i++) {
            sb.append(chars.charAt(rnd.nextInt(chars.length())));
        }
        return sb.toString();
    }
}

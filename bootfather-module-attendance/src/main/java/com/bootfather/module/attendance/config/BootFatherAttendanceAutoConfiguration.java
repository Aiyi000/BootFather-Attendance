package com.bootfather.module.attendance.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.ComponentScan;

/**
 * 考勤插件自动装配入口（由独立排班考勤系统 DingAttendence 迁移而来）。
 *
 * <p>可逆装配：关闭 {@code bootfather.plugins.attendance.enabled} 或移除本模块依赖后，
 * 核心系统不受影响。审批流沿用原系统 WarmFlow 引擎（sb4 starter），与平台自带
 * workflow 插件互不依赖、互不横向引用。</p>
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
@MapperScan("com.bootfather.module.attendance.mapper")
@ComponentScan("com.bootfather.module.attendance")
public class BootFatherAttendanceAutoConfiguration {
}

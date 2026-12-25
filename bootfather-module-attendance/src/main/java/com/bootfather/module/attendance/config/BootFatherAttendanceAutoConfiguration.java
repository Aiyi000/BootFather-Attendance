package com.bootfather.module.attendance.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 考勤插件自动装配入口（由独立排班考勤系统 DingAttendence 迁移而来）。
 *
 * <p>可逆装配：关闭 {@code bootfather.plugins.attendance.enabled} 或移除本模块依赖后，
 * 核心系统不受影响。审批流沿用原系统 WarmFlow 引擎（sb4 starter），与平台自带
 * workflow 插件互不依赖、互不横向引用。@EnableScheduling 为每日核对定时任务启用
 * （平台无现成调度框架，插件关闭时定时任务一并停用）。</p>
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
@MapperScan("com.bootfather.module.attendance.mapper")
@EnableConfigurationProperties(AttendanceDingTalkProperties.class)
@ComponentScan("com.bootfather.module.attendance")
@EnableScheduling
public class BootFatherAttendanceAutoConfiguration {
}

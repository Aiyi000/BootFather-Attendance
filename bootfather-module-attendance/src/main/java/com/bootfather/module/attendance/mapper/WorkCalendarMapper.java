package com.bootfather.module.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bootfather.module.attendance.domain.WorkCalendarDayEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 工作日历例外日期 Mapper。
 *
 * <p>注意：自定义 @Select 不走 MyBatis-Plus 逻辑删除与租户拦截的自动拼接，
 * 故显式带 deleted = 0；租户隔离在单公司场景关闭多租户后 tenant_id 恒为 0，
 * 后续若启用多租户需在此补 tenant_id 条件（记录为遗留事项）。</p>
 */
@Mapper
public interface WorkCalendarMapper extends BaseMapper<WorkCalendarDayEntity> {

    @Select("SELECT * FROM bf_att_work_calendar WHERE cal_date = #{date} AND deleted = 0")
    Optional<WorkCalendarDayEntity> findByDate(@Param("date") LocalDate date);

    @Select("SELECT * FROM bf_att_work_calendar WHERE cal_date >= #{start} AND cal_date <= #{end} "
            + "AND deleted = 0 ORDER BY cal_date")
    List<WorkCalendarDayEntity> findBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);
}

package com.bootfather.module.attendance.mapper;

import com.bootfather.module.attendance.domain.LeaveBalance;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Optional;

@Mapper
public interface LeaveBalanceMapper extends BaseMapper<LeaveBalance> {
    @Select("SELECT * FROM bf_att_leave_balance WHERE deleted = 0 AND employee_id = #{employeeId} AND leave_type_code = #{typeCode} AND balance_year = #{year}")
    Optional<LeaveBalance> findByEmployeeTypeYear(Long employeeId, String typeCode, int year);

    @Select("SELECT * FROM bf_att_leave_balance WHERE deleted = 0 AND employee_id = #{employeeId} AND balance_year = #{year}")
    List<LeaveBalance> findByEmployeeAndYear(Long employeeId, int year);
}

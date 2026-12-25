package com.bootfather.module.attendance.mapper;

import com.bootfather.module.attendance.domain.LeaveRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface LeaveMapper extends BaseMapper<LeaveRecord> {
    @Select("SELECT * FROM bf_att_leave_record WHERE deleted = 0 AND employee_id = #{employeeId}")
    List<LeaveRecord> findByEmployeeId(Long employeeId);

    @Select("SELECT * FROM bf_att_leave_record WHERE deleted = 0 AND employee_id = #{emp} AND status = 'APPROVED' AND start_date <= #{date} AND end_date >= #{date}")
    List<LeaveRecord> findApprovedOnDate(Long emp, LocalDate date);

    @Select("SELECT * FROM bf_att_leave_record WHERE deleted = 0 AND status = 'APPROVED' AND start_date <= #{end} AND end_date >= #{start}")
    List<LeaveRecord> findApprovedInRange(LocalDate start, LocalDate end);

    @Select("SELECT * FROM bf_att_leave_record WHERE deleted = 0 AND approval_id = #{approvalId}")
    List<LeaveRecord> findByApprovalId(Long approvalId);
}

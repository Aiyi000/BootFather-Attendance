package com.bootfather.module.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bootfather.module.attendance.domain.EmployeeEntity;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 考勤员工扩展档案 Mapper。
 *
 * <p>自定义查询走 MyBatis-Plus 条件构造器（逻辑删除自动拼接）；租户条件同节假日历口径，
 * 单公司关闭多租户时 tenant_id 恒 0，启用多租户时需补（遗留事项）。</p>
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<EmployeeEntity> {

    /** 按钉钉 userid 查员工档案（原 findByUserid 口径）。 */
    @Select("SELECT * FROM bf_att_employee WHERE dingtalk_userid = #{userid} AND deleted = 0")
    Optional<EmployeeEntity> findByUserid(@Param("userid") String userid);

    /** 按部门名查员工（JOIN IAM 部门，原 findByDeptName 口径）。 */
    @Select("SELECT e.* FROM bf_att_employee e JOIN bf_iam_department d ON d.id = e.dept_id AND d.deleted = 0 "
            + "WHERE d.dept_name = #{deptName} AND e.deleted = 0 ORDER BY e.id")
    List<EmployeeEntity> findByDeptName(@Param("deptName") String deptName);
}

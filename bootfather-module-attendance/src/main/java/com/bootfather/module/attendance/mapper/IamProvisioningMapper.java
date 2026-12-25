package com.bootfather.module.attendance.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * IAM 主数据开通写入（阶段 2d 钉钉同步/免登专用，2a 只读边界的受控例外）。
 *
 * <p>仅两处写入且都幂等守卫：① 人员同步按部门名匹配不到时自动建部门（挂根节点，
 * dept_code 用 DT- 前缀 + 名称哈希，建后管理员可在 IAM 页面调整层级）；
 * ② 免登/扫码首次登录自动建普通员工账号（STAFF_MEMBER 角色、随机密码哈希，
 * 不支持账号密码登录）并回填员工档案 iam_user_id。部门/账号的日常维护仍走平台
 * IAM 页面，本 Mapper 不提供改删。</p>
 */
@Mapper
public interface IamProvisioningMapper {

    /** 按部门名查未删除部门 id（同名取首个）。 */
    @Select("SELECT id FROM bf_iam_department WHERE dept_name = #{deptName} AND deleted = 0 ORDER BY id LIMIT 1")
    Long findDeptIdByName(@Param("deptName") String deptName);

    /** 自动建部门（根节点下，ancestors='0'）。 */
    @Insert("INSERT INTO bf_iam_department (id, tenant_id, parent_id, ancestors, dept_code, dept_name, "
            + "leader_name, sort_order, status, created_by, updated_by) "
            + "VALUES (#{id}, 0, 0, '0', #{deptCode}, #{deptName}, '', 999, 'ACTIVE', 'dingtalk-sync', 'dingtalk-sync')")
    int insertDepartment(@Param("id") long id, @Param("deptCode") String deptCode,
                         @Param("deptName") String deptName);

    /** 用户名是否已被占用（含已删除行，避免与历史账号撞名）。 */
    @Select("SELECT COUNT(*) FROM bf_iam_user WHERE username = #{username}")
    long countUsername(@Param("username") String username);

    /** 自动建平台账号（随机密码哈希，status=ACTIVE）。 */
    @Insert("INSERT INTO bf_iam_user (id, tenant_id, username, password_hash, display_name, department_id, "
            + "status, created_by, updated_by) VALUES (#{id}, 0, #{username}, #{passwordHash}, "
            + "#{displayName}, #{departmentId}, 'ACTIVE', 'dingtalk-login', 'dingtalk-login')")
    int insertUser(@Param("id") long id, @Param("username") String username,
                   @Param("passwordHash") String passwordHash, @Param("displayName") String displayName,
                   @Param("departmentId") Long departmentId);

    /** 按角色编码查角色 id。 */
    @Select("SELECT id FROM bf_iam_role WHERE role_code = #{roleCode} AND deleted = 0 ORDER BY id LIMIT 1")
    Long findRoleIdByCode(@Param("roleCode") String roleCode);

    /** 给账号授角色。 */
    @Insert("INSERT INTO bf_iam_user_role (id, tenant_id, user_id, role_id) VALUES (#{id}, 0, #{userId}, #{roleId})")
    int insertUserRole(@Param("id") long id, @Param("userId") long userId, @Param("roleId") long roleId);

    /** 回填员工档案关联账号。 */
    @Update("UPDATE bf_att_employee SET iam_user_id = #{iamUserId} WHERE id = #{employeeId} AND deleted = 0")
    int linkEmployeeAccount(@Param("employeeId") long employeeId, @Param("iamUserId") long iamUserId);
}

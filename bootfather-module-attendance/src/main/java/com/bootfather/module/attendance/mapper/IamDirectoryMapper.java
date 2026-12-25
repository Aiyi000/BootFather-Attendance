package com.bootfather.module.attendance.mapper;

import com.bootfather.module.attendance.model.DepartmentOptionView;
import com.bootfather.module.attendance.model.DirectoryUserRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 平台 IAM 目录只读查询（部门树/账号存在性）。
 *
 * <p>考勤插件按平台规范只依赖 core-framework/core-auth/core-tenant 契约，
 * 不横向依赖 core-system，故部门/账号主数据以只读 SQL 读取 bf_iam_* 表，
 * 绝不在此写入（部门与账号的维护走平台 IAM 页面）。</p>
 */
@Mapper
public interface IamDirectoryMapper {

    /** 全部启用部门（部门下拉/树展示用，按排序与 id）。 */
    @Select("SELECT id, parent_id AS \"parentId\", dept_name AS \"deptName\", sort_order AS \"sortOrder\" FROM bf_iam_department "
            + "WHERE deleted = 0 AND status = 'ACTIVE' ORDER BY sort_order, id")
    List<DepartmentOptionView> listDepartments();

    /** 部门是否存在且启用。 */
    @Select("SELECT COUNT(*) FROM bf_iam_department WHERE id = #{deptId} AND deleted = 0 AND status = 'ACTIVE'")
    long countActiveDepartment(@Param("deptId") Long deptId);

    /** 平台账号是否存在且未删除。 */
    @Select("SELECT COUNT(*) FROM bf_iam_user WHERE id = #{userId} AND deleted = 0")
    long countUser(@Param("userId") Long userId);

    String USER_SELECT = "SELECT u.id, u.username, u.display_name AS \"displayName\", "
            + "u.department_id AS \"departmentId\", d.dept_name AS \"deptName\", u.status, "
            + "e.id AS \"employeeId\", "
            + "CASE WHEN EXISTS (SELECT 1 FROM bf_iam_user_role ur JOIN bf_iam_role r ON r.id = ur.role_id "
            + "WHERE ur.user_id = u.id AND r.role_code = 'SUPER_ADMIN' AND r.deleted = 0) THEN 1 ELSE 0 END AS \"superAdmin\", "
            + "CASE WHEN EXISTS (SELECT 1 FROM bf_iam_user_role ur JOIN bf_iam_role r ON r.id = ur.role_id "
            + "WHERE ur.user_id = u.id AND r.role_code = 'HR' AND r.deleted = 0) THEN 1 ELSE 0 END AS \"hr\", "
            + "CASE WHEN EXISTS (SELECT 1 FROM bf_iam_user_role ur JOIN bf_iam_role r ON r.id = ur.role_id "
            + "WHERE ur.user_id = u.id AND r.role_code = 'DEPT_MANAGER' AND r.deleted = 0) THEN 1 ELSE 0 END AS \"deptManager\", "
            + "CASE WHEN EXISTS (SELECT 1 FROM bf_iam_user_role ur JOIN bf_iam_role r ON r.id = ur.role_id "
            + "WHERE ur.user_id = u.id AND r.role_code = 'STAFF_MEMBER' AND r.deleted = 0) THEN 1 ELSE 0 END AS \"staff\" "
            + "FROM bf_iam_user u "
            + "LEFT JOIN bf_iam_department d ON d.id = u.department_id AND d.deleted = 0 "
            + "LEFT JOIN bf_att_employee e ON e.iam_user_id = u.id AND e.deleted = 0 "
            + "WHERE u.deleted = 0 ";

    /** 按账号 id 查目录行。 */
    @Select(USER_SELECT + "AND u.id = #{userId}")
    DirectoryUserRow findUserById(@Param("userId") Long userId);

    /** 按用户名查目录行。 */
    @Select(USER_SELECT + "AND u.username = #{username}")
    DirectoryUserRow findUserByUsername(@Param("username") String username);

    /** 按关联考勤员工档案 id 查账号（一个档案至多一个账号，取首个）。 */
    @Select(USER_SELECT + "AND e.id = #{employeeId} ORDER BY u.id")
    java.util.List<DirectoryUserRow> findUsersByEmployeeId(@Param("employeeId") Long employeeId);

    /** 拥有指定平台角色编码的全部账号（按 id 升序，含停用，调用方按 enabled 过滤）。 */
    @Select(USER_SELECT + "AND EXISTS (SELECT 1 FROM bf_iam_user_role ur JOIN bf_iam_role r ON r.id = ur.role_id "
            + "WHERE ur.user_id = u.id AND r.role_code = #{roleCode} AND r.deleted = 0) ORDER BY u.id")
    java.util.List<DirectoryUserRow> findUsersByRoleCode(@Param("roleCode") String roleCode);

    /** 指定部门（IAM id）的全部账号。 */
    @Select(USER_SELECT + "AND u.department_id = #{deptId} ORDER BY u.id")
    java.util.List<DirectoryUserRow> findUsersByDeptId(@Param("deptId") Long deptId);

    /** 指定部门名（审批单快照口径）的全部账号。 */
    @Select(USER_SELECT + "AND d.dept_name = #{deptName} ORDER BY u.id")
    java.util.List<DirectoryUserRow> findUsersByDeptName(@Param("deptName") String deptName);

    /** 全部启用账号。 */
    @Select(USER_SELECT + "AND u.status = 'ACTIVE' ORDER BY u.id")
    java.util.List<DirectoryUserRow> findEnabledUsers();

    /** 部门名（查不到返回 null）。 */
    @Select("SELECT dept_name FROM bf_iam_department WHERE id = #{deptId} AND deleted = 0")
    String deptNameById(@Param("deptId") Long deptId);

    /** 按部门名找部门 id（同名取首个，查不到返回 null）。 */
    @Select("SELECT id FROM bf_iam_department WHERE dept_name = #{deptName} AND deleted = 0 ORDER BY id")
    java.util.List<Long> deptIdsByName(@Param("deptName") String deptName);
}

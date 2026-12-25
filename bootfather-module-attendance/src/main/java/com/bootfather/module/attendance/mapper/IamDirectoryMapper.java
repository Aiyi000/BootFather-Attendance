package com.bootfather.module.attendance.mapper;

import com.bootfather.module.attendance.model.DepartmentOptionView;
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
}

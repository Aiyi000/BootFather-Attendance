package com.bootfather.module.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bootfather.module.attendance.domain.SyncRunEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** SyncRunEntity Mapper。租户条件同节假日历口径（单公司关多租户无碍，启用需补）。 */
@Mapper
public interface SyncRunMapper extends BaseMapper<SyncRunEntity> {
}

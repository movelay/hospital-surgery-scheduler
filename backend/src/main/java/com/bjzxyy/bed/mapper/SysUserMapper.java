package com.bjzxyy.bed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bjzxyy.bed.domain.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;


@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
    @Select("SELECT * FROM sys_user WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    SysUser lockById(Long id);

    @Select("SELECT * FROM sys_user WHERE username = #{username} AND deleted = 0 FOR UPDATE")
    SysUser lockByUsername(String username);
}

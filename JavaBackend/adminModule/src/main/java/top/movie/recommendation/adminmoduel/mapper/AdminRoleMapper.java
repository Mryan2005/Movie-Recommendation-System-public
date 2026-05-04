package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.adminmoduel.entity.AdminRole;

import java.util.List;

@Mapper
public interface AdminRoleMapper {

    @Select("SELECT ar.* FROM AdminRole ar " +
            "INNER JOIN AdminRoleRelation arr ON ar.id = arr.role_id " +
            "WHERE arr.admin_id = #{adminId}")
    List<AdminRole> findRolesByAdminId(@Param("adminId") Integer adminId);
}

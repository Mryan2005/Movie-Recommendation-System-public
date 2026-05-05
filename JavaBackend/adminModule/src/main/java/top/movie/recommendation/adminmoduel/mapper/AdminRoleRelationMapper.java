package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminRoleRelationMapper {

    @Select("SELECT role_id FROM AdminRoleRelation WHERE admin_id = #{adminId}")
    List<Integer> findRoleIdsByAdminId(@Param("adminId") Integer adminId);

    @Insert("INSERT INTO AdminRoleRelation (admin_id, role_id) VALUES (#{adminId}, #{roleId})")
    int insertRelation(@Param("adminId") Integer adminId, @Param("roleId") Integer roleId);

    @Delete("DELETE FROM AdminRoleRelation WHERE admin_id = #{adminId}")
    int deleteByAdminId(@Param("adminId") Integer adminId);
}

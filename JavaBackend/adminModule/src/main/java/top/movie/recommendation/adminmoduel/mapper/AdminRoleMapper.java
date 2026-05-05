package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.AdminRole;

import java.util.List;

@Mapper
public interface AdminRoleMapper {

    @Select("SELECT ar.* FROM AdminRole ar " +
            "INNER JOIN AdminRoleRelation arr ON ar.id = arr.role_id " +
            "WHERE arr.admin_id = #{adminId}")
    List<AdminRole> findRolesByAdminId(@Param("adminId") Integer adminId);

    @Select("SELECT * FROM AdminRole")
    List<AdminRole> findAll();

    @Select("SELECT * FROM AdminRole WHERE name = #{name}")
    AdminRole findByName(@Param("name") String name);

    @Select("SELECT * FROM AdminRole WHERE id = #{id}")
    AdminRole findById(@Param("id") Integer id);

    @Select("SELECT COUNT(*) FROM AdminRole")
    int countRoles();

    @Update("UPDATE AdminRole SET name = #{name}, description = #{description} WHERE name = #{oldName}")
    int updateRoleByName(@Param("oldName") String oldName,
                         @Param("name") String name,
                         @Param("description") String description);

    @Insert("INSERT INTO AdminRole (name, description) VALUES (#{name}, #{description})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRole(AdminRole role);
}

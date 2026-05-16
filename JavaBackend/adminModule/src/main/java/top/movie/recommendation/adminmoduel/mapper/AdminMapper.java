package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.Admin;

import java.util.List;

@Mapper
public interface AdminMapper {

    @Select("SELECT * FROM Admin WHERE username = #{username}")
    Admin findByUsername(@Param("username") String username);
    
    @Select("SELECT * FROM Admin WHERE id = #{id}")
    Admin findById(@Param("id") Integer id);

    @Select("SELECT * FROM Admin")
    List<Admin> findAll();
    
    @Insert("INSERT INTO Admin (username, password, email, createdAt, updatedAt, role_id) " +
            "VALUES (#{username}, #{password}, #{email}, #{createdAt}, #{updatedAt}, #{roleId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAdmin(Admin admin);

    @Update("UPDATE Admin SET password = #{password}, email = #{email}, updatedAt = #{updatedAt} WHERE id = #{id}")
    int updateAdmin(Admin admin);

    @Update("UPDATE Admin SET role_id = #{roleId}, updatedAt = #{updatedAt} WHERE id = #{adminId}")
    int updateRoleId(@Param("adminId") Integer adminId,
                     @Param("roleId") Integer roleId,
                     @Param("updatedAt") java.time.LocalDateTime updatedAt);

    @Delete("DELETE FROM Admin WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);

    @Select("SELECT * FROM Admin ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<Admin> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM Admin")
    int countAll();

    @Select("SELECT COUNT(*) FROM Admin WHERE username LIKE CONCAT('%', #{keyword}, '%')")
    int countByUsername(@Param("keyword") String keyword);

    @Select("SELECT * FROM Admin WHERE username LIKE CONCAT('%', #{keyword}, '%') ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<Admin> searchByUsername(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    @Delete("<script>DELETE FROM Admin WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteByIds(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM AdminRoleRelation WHERE admin_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteRoleRefs(@Param("ids") List<Integer> ids);
}

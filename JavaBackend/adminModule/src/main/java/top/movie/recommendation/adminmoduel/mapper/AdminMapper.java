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
    
    @Insert("INSERT INTO Admin (username, password, email, createdAt, updatedAt) " +
            "VALUES (#{username}, #{password}, #{email}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAdmin(Admin admin);

    @Update("UPDATE Admin SET password = #{password}, email = #{email}, updatedAt = #{updatedAt} WHERE id = #{id}")
    int updateAdmin(Admin admin);

    @Delete("DELETE FROM Admin WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);
}

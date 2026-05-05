package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import top.movie.recommendation.adminmoduel.entity.AdminOperationLog;

@Mapper
public interface AdminOperationLogMapper {

    @Insert("INSERT INTO AdminOperationLog (admin_id, operation) VALUES (#{adminId}, #{operation})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertLog(AdminOperationLog log);
}

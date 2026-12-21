package cn.campus.smartlab.mapper;
import cn.campus.smartlab.entity.User; import org.apache.ibatis.annotations.*;
@Mapper public interface UserMapper {
    @Select("select id,username,display_name,password,role,major from users where username=#{username} and password=#{password} limit 1") User login(String username,String password);
}

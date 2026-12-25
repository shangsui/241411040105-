package cn.campus.smartlab.mapper;

import cn.campus.smartlab.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserMapper {

    @Select("select id, username, display_name, password, role, major from users where username = #{username} limit 1")
    User findByUsername(String username);

    @Select("select id, username, display_name, password, role, major from users")
    List<User> findAll();

    @Update("update users set password = #{password} where id = #{id}")
    int updatePassword(Long id, String password);

    @Select("select id from users where role in ('TEACHER', 'ADMIN')")
    List<Long> findApproverIds();
}

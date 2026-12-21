package cn.campus.smartlab.mapper;
import cn.campus.smartlab.entity.Lab; import org.apache.ibatis.annotations.*; import java.util.List;
@Mapper public interface LabMapper {
    @Select("select id,name,building,floor,capacity,status,focus,equipment_summary,image_url,created_at from labs where status='OPEN' order by building,floor,id") List<Lab> findOpenLabs();
    @Select("select id,name,building,floor,capacity,status,focus,equipment_summary,image_url,created_at from labs where id=#{id}") Lab findById(Long id);
}

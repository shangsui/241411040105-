package cn.campus.smartlab.service;
import cn.campus.smartlab.entity.Lab; import cn.campus.smartlab.mapper.LabMapper; import org.springframework.stereotype.Service; import java.util.List;
@Service public class LabService { private final LabMapper mapper; public LabService(LabMapper mapper){this.mapper=mapper;} public List<Lab> list(){return mapper.findOpenLabs();} public Lab get(Long id){return mapper.findById(id);} }


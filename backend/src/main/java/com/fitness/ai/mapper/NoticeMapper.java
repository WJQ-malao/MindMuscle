package com.fitness.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fitness.ai.entity.Notice;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface NoticeMapper extends BaseMapper<Notice> {

    @Update("UPDATE notice SET read_count = read_count + #{amount} WHERE id = #{id}")
    int incrementRead(@Param("id") Long id, @Param("amount") int amount);
}

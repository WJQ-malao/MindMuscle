package com.fitness.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fitness.ai.entity.DietRecord;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

public interface DietRecordMapper extends BaseMapper<DietRecord> {

    @Select("SELECT DISTINCT record_date FROM diet_record " +
            "WHERE user_id = #{userId} AND record_date BETWEEN #{start} AND #{end}")
    List<LocalDate> distinctDates(@Param("userId") Long userId,
                                  @Param("start") LocalDate start,
                                  @Param("end") LocalDate end);
}

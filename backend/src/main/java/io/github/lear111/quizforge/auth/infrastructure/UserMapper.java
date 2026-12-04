package io.github.lear111.quizforge.auth.infrastructure;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

@Mapper
public interface UserMapper extends BaseMapper<UserRow> {

    default Optional<UserRow> findByNormalizedUsername(String normalizedUsername) {
        UserRow user = selectOne(Wrappers.<UserRow>lambdaQuery()
                .eq(UserRow::getUsernameNormalized, normalizedUsername));
        return Optional.ofNullable(user);
    }
}
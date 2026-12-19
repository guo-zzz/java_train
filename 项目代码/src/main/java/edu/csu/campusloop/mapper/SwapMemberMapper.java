package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.SwapMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SwapMemberMapper {
    SwapMember findById(@Param("id") Integer id);
    int insert(SwapMember row);

    boolean hasMember(@Param("groupId") Integer groupId, @Param("userId") Integer userId);

    java.util.List<SwapMember> members(@Param("id") Integer id);

    int change(@Param("m") SwapMember m);
}

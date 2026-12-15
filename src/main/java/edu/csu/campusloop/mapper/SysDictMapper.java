package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.SysDict;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysDictMapper {
    SysDict findById(@Param("id") Integer id);
    int insert(SysDict row);

    SysDict findEnabled(@Param("type") String type, @Param("code") String code);
    java.util.List<SysDict> listEnabled(@Param("type") String type);

    /** 管理端查看：含停用项，按 sort_no 排序。 */
    java.util.List<SysDict> listByType(@Param("type") String type);

    /** 判重：uk_dict(type, code) 不含 is_deleted，软删过的编码同样占用唯一键。 */
    SysDict findByTypeAndCode(@Param("type") String type, @Param("code") String code);

    SysDict findForUpdate(@Param("type") String type, @Param("code") String code);

    int update(@Param("type") String type, @Param("code") String code, @Param("label") String label,
               @Param("valueJson") String valueJson, @Param("status") Integer status,
               @Param("sortNo") Integer sortNo);

    /** 被业务数据引用的字典项不允许删除，只能改 status=0 停用。 */
    long countReferences(@Param("type") String type, @Param("code") String code);

    int softDelete(@Param("type") String type, @Param("code") String code);
}

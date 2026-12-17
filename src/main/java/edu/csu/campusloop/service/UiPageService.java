package edu.csu.campusloop.service;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ItemIdDto;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.mapper.ClubMapper;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Service
public class UiPageService {
    public record Option(String value, String label) {}
    public record Profile(String alias, String campus, Integer creditScore) {}

    private final CategoryMapper categories;
    private final CourseMapper courses;
    private final ClubMapper clubs;
    private final SysDictMapper dictionary;
    private final UserMapper users;
    private final ItemService items;
    private final FileStorageService files;

    public UiPageService(CategoryMapper categories, CourseMapper courses, ClubMapper clubs, SysDictMapper dictionary,
                         UserMapper users, ItemService items, FileStorageService files) {
        this.categories = categories;
        this.courses = courses;
        this.clubs = clubs;
        this.dictionary = dictionary;
        this.users = users;
        this.items = items;
        this.files = files;
    }

    public List<Option> categories(boolean rootsOnly) {
        return categories.findEnabled().stream().filter(row -> !rootsOnly || row.parentId == null)
                .map(row -> new Option(row.id.toString(), row.name)).toList();
    }

    public List<Option> courses() {
        return courses.findEnabled().stream().map(row -> new Option(row.id.toString(), row.name)).toList();
    }

    public List<Option> tradePlaces(String campus) {
        return dictionary.listEnabled("place").stream()
                .filter(row -> campus != null && row.valueJson != null && campus.equals(
                        tools.jackson.databind.json.JsonMapper.shared().readTree(row.valueJson).path("campus").asString()))
                .map(row -> new Option(row.dictCode, row.label)).toList();
    }

    public List<Option> campuses() {
        return options("campus");
    }

    /** 离校清单的接收社团下拉：只给仍在接收的社团，暂停接收的选中后保存会被服务端拒绝。 */
    public List<Option> receivingClubs() {
        return clubs.findList("", Statuses.Club.RECEIVING.code()).stream()
                .map(row -> new Option(row.id.toString(), row.acceptScope == null ? row.name
                        : row.name + " · " + row.acceptScope))
                .toList();
    }

    public List<Option> conditions() {
        return options("condition");
    }

    private List<Option> options(String type) {
        return dictionary.listEnabled(type).stream().map(row -> new Option(row.dictCode, row.label)).toList();
    }

    public Profile profile() {
        var user = users.findById(UserContext.require().userId());
        BizException.isTrue(user != null, ResultCode.NOT_FOUND);
        var campus = dictionary.findEnabled("campus", user.campus);
        return new Profile(user.publicAlias, campus == null ? null : campus.label, user.creditScore);
    }

    public FileStorageService.Download itemImage(int itemId, int position) {
        var paths = items.detail(new ItemIdDto(itemId)).data().images();
        BizException.isTrue(position >= 0 && position < paths.size(), ResultCode.NOT_FOUND);
        String path = paths.get(position);
        String type = path.endsWith(".png") ? "image/png" : path.endsWith(".webp") ? "image/webp" : "image/jpeg";
        return new FileStorageService.Download(files.load(path), "item-image", MediaType.parseMediaType(type), true);
    }

    public FileStorageService.Download avatarImage(int userId) {
        var user = users.findById(userId);
        BizException.isTrue(user != null && user.avatarPath != null && !user.avatarPath.isBlank(),
                ResultCode.NOT_FOUND);
        String path = user.avatarPath;
        String type = path.endsWith(".png") ? "image/png" : path.endsWith(".webp") ? "image/webp" : "image/jpeg";
        return new FileStorageService.Download(files.load(path), "avatar", MediaType.parseMediaType(type), true);
    }
}

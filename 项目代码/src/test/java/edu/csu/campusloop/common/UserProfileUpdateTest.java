package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.csu.campusloop.dto.ProfileUpdateDto;
import edu.csu.campusloop.entity.SysDict;
import edu.csu.campusloop.entity.User;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.FileStorageService;
import edu.csu.campusloop.service.ProfileService;
import edu.csu.campusloop.service.impl.UserServiceImpl;
import edu.csu.campusloop.vo.ProfileView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** 放在 common 包只是为了直接调用包私有的 UserContext.bind/clear，不改业务可见性。 */
@ExtendWith(MockitoExtension.class)
class UserProfileUpdateTest {
    @Mock
    private UserMapper users;
    @Mock
    private SysDictMapper dictionary;
    @Mock
    private BCryptPasswordEncoder passwords;
    @Mock
    private SessionManager sessions;
    @Mock
    private ProfileService profiles;
    @Mock
    private FileStorageService storage;

    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserServiceImpl(users, dictionary, passwords, sessions, profiles, storage);
        UserContext.bind(new UserContext.Principal(2, Role.STUDENT, "main", null, 3));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private User stored() {
        User row = new User();
        row.id = 2;
        row.phone = "13800001111";
        row.avatarPath = "avatar.png";
        row.campus = "main";
        return row;
    }

    private void respondSaved() {
        when(profiles.profile()).thenReturn(Result.ok(
                new ProfileView(2, "demo_student", "演示学生", "student", "main", 100, 3, "avatar.png", "13800001111")));
    }

    @Test
    void omittedFieldsKeepStoredValues() {
        when(dictionary.findEnabled("campus", "xy")).thenReturn(new SysDict());
        when(users.findById(2)).thenReturn(stored());
        when(users.updateProfile(2, "13800001111", "avatar.png", "xy")).thenReturn(1);
        respondSaved();

        Result<ProfileView> result = service.updateProfile(new ProfileUpdateDto(null, null, "xy"));

        assertEquals(0, result.code());
        verify(users).updateProfile(2, "13800001111", "avatar.png", "xy");
    }

    @Test
    void blankPhoneClearsStoredValue() {
        when(users.findById(2)).thenReturn(stored());
        when(users.updateProfile(2, null, "avatar.png", "main")).thenReturn(1);
        respondSaved();

        Result<ProfileView> result = service.updateProfile(new ProfileUpdateDto("   ", null, null));

        assertEquals(0, result.code());
        verify(users).updateProfile(2, null, "avatar.png", "main");
    }

    @Test
    void allFieldsOmittedIsRejected() {
        BizException error = assertThrows(BizException.class,
                () -> service.updateProfile(new ProfileUpdateDto(null, null, null)));

        assertEquals(ResultCode.PARAM_ERROR, error.resultCode());
        verifyNoInteractions(users);
    }

    @Test
    void unknownCampusIsRejected() {
        when(dictionary.findEnabled("campus", "nope")).thenReturn(null);

        BizException error = assertThrows(BizException.class,
                () -> service.updateProfile(new ProfileUpdateDto(null, null, "nope")));

        assertEquals(ResultCode.PARAM_ERROR, error.resultCode());
        verifyNoInteractions(users);
    }
}

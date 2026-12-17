package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 头像上传的落库与旧文件清理时机测试，置于 common 包以复用包私有的 UserContext。 */
@ExtendWith(MockitoExtension.class)
class AvatarUploadServiceTest {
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
    private MockMultipartFile file;

    @BeforeEach
    void setUp() {
        service = new UserServiceImpl(users, dictionary, passwords, sessions, profiles, storage);
        UserContext.bind(new UserContext.Principal(2, Role.STUDENT, "main", null, 3));
        file = new MockMultipartFile("file", "avatar.png", "image/png", new byte[]{1, 2, 3});
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private User stored(String avatarPath) {
        User row = new User();
        row.id = 2;
        row.avatarPath = avatarPath;
        return row;
    }

    @Test
    void uploadStoresAvatarUpdatesColumnAndDeletesOldFileAfterCommit() {
        String next = "upload/avatar/202612/new.png";
        String previous = "upload/avatar/202611/old.png";
        when(users.findById(2)).thenReturn(stored(previous));
        when(storage.store(file, FileStorageService.FileKind.AVATAR))
                .thenReturn(new FileStorageService.StoredFile(next, 3, "image/png"));
        when(users.updateAvatar(2, next)).thenReturn(1);
        when(profiles.profile()).thenReturn(Result.ok(
                new ProfileView(2, "demo_student", "演示学生", "student", "main", 100, 3, next, null)));
        TransactionSynchronizationManager.initSynchronization();

        var result = service.uploadAvatar(file);

        assertEquals(0, result.code());
        assertEquals(next, result.data().avatarPath());
        verify(storage).store(file, FileStorageService.FileKind.AVATAR);
        verify(users).updateAvatar(2, next);
        verify(storage, never()).deleteQuietly(anyString());
        for (TransactionSynchronization task : TransactionSynchronizationManager.getSynchronizations()) {
            task.afterCommit();
        }
        verify(storage).deleteQuietly(previous);
    }

    @Test
    void failedColumnUpdatePropagatesAndNeverDeletesOldAvatar() {
        String next = "upload/avatar/202612/new.png";
        when(users.findById(2)).thenReturn(stored("upload/avatar/202611/old.png"));
        when(storage.store(file, FileStorageService.FileKind.AVATAR))
                .thenReturn(new FileStorageService.StoredFile(next, 3, "image/png"));
        when(users.updateAvatar(2, next)).thenReturn(0);
        TransactionSynchronizationManager.initSynchronization();

        BizException error = assertThrows(BizException.class, () -> service.uploadAvatar(file));

        assertEquals(ResultCode.SYSTEM_ERROR, error.resultCode());
        verify(storage, never()).deleteQuietly(any());
    }

    @Test
    void nonAvatarPathIsNeverScheduledForDeletion() {
        String next = "upload/avatar/202612/new.png";
        when(users.findById(2)).thenReturn(stored("avatar.png"));
        when(storage.store(file, FileStorageService.FileKind.AVATAR))
                .thenReturn(new FileStorageService.StoredFile(next, 3, "image/png"));
        when(users.updateAvatar(2, next)).thenReturn(1);
        when(profiles.profile()).thenReturn(Result.ok(
                new ProfileView(2, "demo_student", "演示学生", "student", "main", 100, 3, next, null)));
        TransactionSynchronizationManager.initSynchronization();

        assertEquals(0, service.uploadAvatar(file).code());
        for (TransactionSynchronization task : TransactionSynchronizationManager.getSynchronizations()) {
            task.afterCommit();
        }
        verify(storage, never()).deleteQuietly(anyString());
        assertTrue(TransactionSynchronizationManager.isSynchronizationActive());
    }

    @Test
    void firstUploadRecordsDetailWithoutPathInAuditSummary() {
        String next = "upload/avatar/202612/new.png";
        when(users.findById(2)).thenReturn(stored(null));
        when(storage.store(file, FileStorageService.FileKind.AVATAR))
                .thenReturn(new FileStorageService.StoredFile(next, 3, "image/png"));
        when(users.updateAvatar(2, next)).thenReturn(1);
        when(profiles.profile()).thenReturn(Result.ok(
                new ProfileView(2, "demo_student", "演示学生", "student", "main", 100, 3, next, null)));
        TransactionSynchronizationManager.initSynchronization();

        assertEquals(0, service.uploadAvatar(file).code());

        assertEquals("before=null, after=null, reason=0, detail=首次上传头像",
                AuditContext.take().summary());
    }

    @Test
    void replacementRecordsDetailWithoutPathInAuditSummary() {
        String next = "upload/avatar/202612/new.png";
        String previous = "upload/avatar/202611/old.png";
        when(users.findById(2)).thenReturn(stored(previous));
        when(storage.store(file, FileStorageService.FileKind.AVATAR))
                .thenReturn(new FileStorageService.StoredFile(next, 3, "image/png"));
        when(users.updateAvatar(2, next)).thenReturn(1);
        when(profiles.profile()).thenReturn(Result.ok(
                new ProfileView(2, "demo_student", "演示学生", "student", "main", 100, 3, next, null)));
        TransactionSynchronizationManager.initSynchronization();

        assertEquals(0, service.uploadAvatar(file).code());

        String summary = AuditContext.take().summary();
        assertEquals("before=null, after=null, reason=0, detail=更换头像", summary);
        assertFalse(summary.contains("upload/avatar/"));
    }
}

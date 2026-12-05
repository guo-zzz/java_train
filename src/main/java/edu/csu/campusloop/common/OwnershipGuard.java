package edu.csu.campusloop.common;

import edu.csu.campusloop.mapper.ChatMemberMapper;
import edu.csu.campusloop.mapper.SwapMemberMapper;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class OwnershipGuard {
    private final ChatMemberMapper chatMembers;
    private final SwapMemberMapper swapMembers;

    public OwnershipGuard(ChatMemberMapper chatMembers, SwapMemberMapper swapMembers) {
        this.chatMembers = chatMembers;
        this.swapMembers = swapMembers;
    }

    public void requireOwner(Integer ownerId, String biz) {
        var user = UserContext.require();
        BizException.isTrue(ownerId != null, ResultCode.NOT_FOUND);
        BizException.isTrue(Objects.equals(user.userId(), ownerId), ResultCode.FORBIDDEN);
    }

    public void requireAdmin() {
        BizException.isTrue(UserContext.require().role() == Role.ADMIN, ResultCode.FORBIDDEN);
    }

    public UserContext.Principal requireVerifiedStudent() {
        var user = UserContext.require();
        BizException.isTrue(user.role() == Role.STUDENT
                && (Integer.valueOf(Statuses.Verify.EMAIL_VERIFIED.code()).equals(user.verifyStatus())
                || Integer.valueOf(Statuses.Verify.APPROVED.code()).equals(user.verifyStatus())), ResultCode.FORBIDDEN);
        return user;
    }

    public void requireClub(Integer clubId) {
        var current = UserContext.require();
        BizException.isTrue(clubId != null && current.role() == Role.CLUB && clubId.equals(current.clubId()),
                ResultCode.FORBIDDEN);
    }

    public void requireParticipant(Integer first, Integer second) {
        Integer userId = UserContext.require().userId();
        BizException.isTrue(userId.equals(first) || userId.equals(second), ResultCode.FORBIDDEN);
    }

    public void requireSwapMember(Integer groupId) {
        BizException.isTrue(swapMembers.hasMember(groupId, UserContext.require().userId()), ResultCode.FORBIDDEN);
    }

    public void requireChatMember(Integer sessionId) {
        BizException.isTrue(chatMembers.hasMember(sessionId, UserContext.require().userId()), ResultCode.FORBIDDEN);
    }

    public void requireAssignee(Integer handlerId) {
        BizException.isTrue(UserContext.require().userId().equals(handlerId), ResultCode.FORBIDDEN);
    }
}

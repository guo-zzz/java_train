package edu.csu.campusloop.common;

public final class Statuses {
    private Statuses() {
    }

    public enum User {
        DISABLED(0), ENABLED(1);

        private final int code;

        User(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Verify {
        UNVERIFIED(0), EMAIL_VERIFIED(1), PENDING_REVIEW(2), APPROVED(3), REJECTED(4);

        private final int code;

        Verify(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }

        public static boolean permitsStudentActivity(Integer status) {
            return status != null && (status == EMAIL_VERIFIED.code() || status == APPROVED.code());
        }
    }

    public enum Category {
        DISABLED(0), ENABLED(1);

        private final int code;

        Category(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Item {
        PENDING(0), LIVE(1), LOCKED(2), COMPLETE(3), OFF_SHELF(4), REJECTED(5);

        private final int code;

        Item(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Skill {
        CLOSED(0), OPEN(1);

        private final int code;

        Skill(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum SkillType {
        OFFER(0), NEED(1);

        private final int code;

        SkillType(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Order {
        PENDING(0), CONFIRMED(1), HANDOVER(2), COMPLETE(3), CANCELLED(4), BREACH(5);

        private final int code;

        Order(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Donation {
        PENDING(0), RECEIVING(1), RECEIVED(2), REJECTED(3), CANCELLED(4);

        private final int code;

        Donation(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Certificate {
        NOT_READY(0), PENDING(1), AVAILABLE(2), FAILED(3);

        private final int code;

        Certificate(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Report {
        PENDING(0), INVESTIGATING(1), UPHELD(2), DISMISSED(3);

        private final int code;

        Report(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Activity {
        DRAFT(0), ENROLLING(1), IN_PROGRESS(2), FINISHED(3), CANCELLED(4);

        private final int code;

        Activity(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum ActivityJoin {
        CANCELLED(0), ACTIVE(1);

        private final int code;

        ActivityJoin(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Course {
        DISABLED(0), ENABLED(1);

        private final int code;

        Course(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Demand {
        PENDING(0), OPEN(1), FULFILLED(2), EXPIRED(3), WITHDRAWN(4), REJECTED(5);

        private final int code;

        Demand(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum DemandType {
        COURSE(0), CUSTOM(1);

        private final int code;

        DemandType(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum DemandMatch {
        NOTIFIED(0), VIEWED(1), ORDERED(2), FULFILLED(3), INVALID(4);

        private final int code;

        DemandMatch(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum MatchSource {
        VOLUNTARY(0), SYSTEM(1);

        private final int code;

        MatchSource(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum ChatSession {
        CLOSED(0), OPEN(1);

        private final int code;

        ChatSession(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum ChatMessage {
        BLOCKED(0), NORMAL(1);

        private final int code;

        ChatMessage(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum ChatBlock {
        UNBLOCKED(0), BLOCKED(1);

        private final int code;

        ChatBlock(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Departure {
        OPEN(0), HANDLED(1), CLOSED(2);

        private final int code;

        Departure(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum DepartureItem {
        PENDING(0), TRADED(1), DONATION_PENDING(2), DONATION_REJECTED(3), INELIGIBLE(4);

        private final int code;

        DepartureItem(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Swap {
        PENDING(0), LOCKED(1), HANDOVER(2), COMPLETE(3), CANCELLED(4);

        private final int code;

        Swap(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Template {
        DISABLED(0), ENABLED(1);

        private final int code;

        Template(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Favorite {
        CANCELLED(0), ACTIVE(1);

        private final int code;

        Favorite(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Appeal {
        PENDING(0), UPHELD(1), REJECTED(2);

        private final int code;

        Appeal(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Club {
        PAUSED(0), RECEIVING(1);

        private final int code;

        Club(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Invitation {
        PENDING(0), ACCEPTED(1), COMPLETE(2), REJECTED(3), CANCELLED(4);

        private final int code;

        Invitation(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Dict {
        DISABLED(0), ENABLED(1);

        private final int code;

        Dict(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Outbox {
        PENDING(0), DELIVERED(1), RETRY(2), MANUAL(3);

        private final int code;

        Outbox(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public enum Idempotency {
        PROCESSING(0), SUCCESS(1), FAILED(2);

        private final int code;

        Idempotency(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }
    }
}

package kz.ums.model;

/** Практика (семинар): любая аудитория, кроме лаборатории. */
public final class PracticeLesson extends Lesson {

    public PracticeLesson(Course course, Long teacherId, StudentGroup group, Room room,
                          TimeSlot timeSlot, WeekParity weekParity, Semester semester) {
        super(course, teacherId, group, room, timeSlot, weekParity, semester);
    }

    @Override
    public LessonType getType() {
        return LessonType.PRACTICE;
    }

    @Override
    public boolean isRoomSuitable(Room room, int groupSize) {
        return room.getType() != RoomType.LAB;
    }
}

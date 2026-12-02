package kz.ums.model;

/** Лекция: в лекционной аудитории или в любой другой, кроме лаборатории, если группа там помещается. */
public final class LectureLesson extends Lesson {

    public LectureLesson(Course course, Long teacherId, StudentGroup group, Room room,
                         TimeSlot timeSlot, WeekParity weekParity, Semester semester) {
        super(course, teacherId, group, room, timeSlot, weekParity, semester);
    }

    @Override
    public LessonType getType() {
        return LessonType.LECTURE;
    }

    @Override
    public boolean isRoomSuitable(Room room, int groupSize) {
        if (room.getType() == RoomType.LECTURE) {
            return true;
        }
        // лаборатория занята оборудованием — лекцию там не проводят
        return room.getType() != RoomType.LAB && room.fits(groupSize);
    }
}

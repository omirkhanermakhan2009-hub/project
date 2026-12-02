package kz.ums.model;

/** Лабораторная: только компьютерный класс или лаборатория — нужно оборудование. */
public final class LabLesson extends Lesson {

    public LabLesson(Course course, Long teacherId, StudentGroup group, Room room,
                     TimeSlot timeSlot, WeekParity weekParity, Semester semester) {
        super(course, teacherId, group, room, timeSlot, weekParity, semester);
    }

    @Override
    public LessonType getType() {
        return LessonType.LAB;
    }

    @Override
    public boolean isRoomSuitable(Room room, int groupSize) {
        return room.getType() == RoomType.COMPUTER || room.getType() == RoomType.LAB;
    }
}

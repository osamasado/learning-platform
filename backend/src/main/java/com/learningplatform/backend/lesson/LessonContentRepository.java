package com.learningplatform.backend.lesson;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonContentRepository extends JpaRepository<LessonContent, UUID> {

    @Query("SELECT c FROM LessonContent c WHERE c.lesson.id = :lessonId ORDER BY c.sortOrder, c.createdAt")
    List<LessonContent> findByLessonId(@Param("lessonId") UUID lessonId);

    Optional<LessonContent> findByIdAndLessonId(UUID id, UUID lessonId);

    /** The distinct lessons whose content uses an uploaded asset (course loaded for availability checks). */
    @Query("SELECT DISTINCT l FROM LessonContent c JOIN c.lesson l JOIN FETCH l.course WHERE c.mediaAsset.id = :assetId")
    List<Lesson> findLessonsUsingAsset(@Param("assetId") UUID assetId);

    /** Non-zero when the asset is used in a lesson of a course the teacher is assigned to. */
    @Query("SELECT COUNT(c) FROM LessonContent c WHERE c.mediaAsset.id = :assetId "
            + "AND c.lesson.course.id IN (SELECT ct.course.id FROM CourseTeacher ct WHERE ct.teacher.id = :teacherId)")
    long countTeacherAccessToAsset(@Param("assetId") UUID assetId, @Param("teacherId") UUID teacherId);
}

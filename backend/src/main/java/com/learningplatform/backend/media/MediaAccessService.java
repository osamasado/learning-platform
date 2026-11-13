package com.learningplatform.backend.media;

import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.learningplatform.backend.assignment.AnswerRepository;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.lesson.LessonContentRepository;
import com.learningplatform.backend.lesson.StudentLessonService;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Who may fetch or attach a private asset (CLAUDE.md section 7: protect private media with
 * authorization).
 * <ul>
 *   <li>Admins: any asset.</li>
 *   <li>Teachers: assets they uploaded, or assets used by lessons or submitted as answers in courses they
 *       are assigned to.</li>
 *   <li>Students: assets used by an <em>unlocked</em> lesson of a course they are actively enrolled
 *       in, so a locked lesson cannot leak its files, and the files they submitted themselves.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class MediaAccessService {

    private final MediaAssetRepository mediaAssetRepository;
    private final LessonContentRepository lessonContentRepository;
    private final StudentLessonService studentLessonService;
    private final AnswerRepository answerRepository;

    public void requireCanDownload(User user, UUID assetId) {
        MediaAsset asset = mediaAssetRepository.findById(assetId)
                .orElseThrow(() -> new NoSuchElementException("No media found with id '" + assetId + "'"));

        boolean allowed = switch (user.getRole()) {
            case Role.ADMIN -> true;
            case Role.TEACHER -> asset.getUploaderId().equals(user.getId())
                    || lessonContentRepository.countTeacherAccessToAsset(assetId, user.getId()) > 0
                    || answerRepository.countTeacherAccessToAsset(assetId, user.getId()) > 0;
            case Role.STUDENT -> studentLessonService.hasUnlockedLessonUsingAsset(user, assetId)
                    || answerRepository.countStudentAccessToAsset(assetId, user.getId()) > 0;
            default -> false;
        };
        if (!allowed) {
            throw new AccessDeniedException("You do not have access to this file.");
        }
    }

    /** A teacher may attach only their own uploads; an admin may attach any. */
    public void requireCanAttach(User user, UUID assetId) {
        MediaAsset asset = mediaAssetRepository.findById(assetId)
                .orElseThrow(() -> new InvalidRequestException("Unknown media asset '" + assetId + "'."));
        if (!Role.ADMIN.equals(user.getRole()) && !asset.getUploaderId().equals(user.getId())) {
            throw new AccessDeniedException("You can only attach files you uploaded.");
        }
    }
}

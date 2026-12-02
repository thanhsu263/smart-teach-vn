package com.smartteach.assignment.service;

import com.smartteach.assignment.dto.AttemptFileResponse;
import com.smartteach.assignment.dto.UploadRequest;
import com.smartteach.assignment.dto.UploadResponse;
import com.smartteach.assignment.entity.Assignment;
import com.smartteach.assignment.entity.Attempt;
import com.smartteach.assignment.entity.AttemptFile;
import com.smartteach.assignment.repository.AttemptFileRepository;
import com.smartteach.common.exception.ApiException;
import com.smartteach.common.storage.FileStorage;
import com.smartteach.common.storage.FileTypes;
import com.smartteach.quiz.dto.QuestionResponse;
import com.smartteach.quiz.entity.QuestionKind;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Files attached to essay answers. The upload is two calls around a direct PUT to the bucket:
 * the server first records the file and hands out a presigned URL, the browser uploads, then the
 * server checks what actually arrived (size and real type) before the file counts.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AttemptFileService {

    public static final long MAX_SIZE = 10L * 1024 * 1024;
    static final int MAX_FILES_PER_QUESTION = 3;
    static final Duration UPLOAD_URL_TTL = Duration.ofMinutes(5);
    static final Duration DOWNLOAD_URL_TTL = Duration.ofMinutes(15);
    /** An upload not checked within this time was abandoned (the URL expired long before). */
    static final Duration ABANDONED_AFTER = Duration.ofHours(1);
    private static final int CLEANUP_BATCH = 100;

    private final AttemptFileRepository fileRepository;
    private final AttemptAccess access;
    private final QuizSnapshots snapshots;
    private final FileStorage storage;
    private final Clock clock;

    public boolean enabled() {
        return storage.enabled();
    }

    public UploadResponse requestUpload(Long attemptId, String token, int position, UploadRequest request) {
        requireStorage();
        Attempt attempt = access.find(attemptId, token);
        Assignment assignment = access.assignmentOf(attempt);
        Instant now = clock.instant();
        AttemptAccess.checkCanAnswer(attempt, assignment, now);

        List<QuestionResponse> questions = snapshots.read(assignment.getQuizSnapshot()).questions();
        if (position < 0 || position >= questions.size() || questions.get(position).kind() != QuestionKind.ESSAY) {
            throw ApiException.badRequest("Files can only be attached to an essay question");
        }
        if (!FileTypes.ALLOWED.contains(request.contentType())) {
            throw ApiException.badRequest("Only JPEG, PNG, WEBP images and PDF files are accepted");
        }
        if (request.size() > MAX_SIZE) {
            throw ApiException.badRequest("A file can be at most 10 MB");
        }
        if (fileRepository.countByAttemptIdAndPosition(attemptId, position) >= MAX_FILES_PER_QUESTION) {
            throw ApiException.conflict("At most " + MAX_FILES_PER_QUESTION + " files per question");
        }

        // The key is random: the student's file name never reaches the bucket path.
        String key = "attempts/" + attemptId + "/" + UUID.randomUUID();
        AttemptFile file = fileRepository.save(new AttemptFile(attemptId, position, key,
                cleanFileName(request.fileName()), request.contentType(), request.size(), now));
        String url = storage.presignUpload(key, request.contentType(), request.size(), UPLOAD_URL_TTL);
        return new UploadResponse(file.getId(), url, now.plus(UPLOAD_URL_TTL));
    }

    /**
     * The presigned URL fixes the declared size and type, but the type is only a header: the first
     * bytes show what the file really is. A file that fails the check is deleted at once.
     */
    public AttemptFileResponse complete(Long attemptId, String token, Long fileId) {
        requireStorage();
        Attempt attempt = access.find(attemptId, token);
        AttemptAccess.checkCanAnswer(attempt, access.assignmentOf(attempt), clock.instant());
        AttemptFile file = findFile(attemptId, fileId);
        if (file.isUploaded()) {
            return toResponse(file);
        }
        Long size = storage.size(file.getObjectKey()).orElse(null);
        if (size == null) {
            throw ApiException.badRequest("The file has not been uploaded yet");
        }
        String realType = size == file.getSizeBytes()
                ? FileTypes.detect(storage.readStart(file.getObjectKey(), FileTypes.HEADER_LENGTH))
                : null;
        if (!file.getContentType().equals(realType)) {
            storage.delete(file.getObjectKey());
            fileRepository.delete(file);
            throw ApiException.badRequest("The file is not a real JPEG, PNG, WEBP or PDF file");
        }
        file.setUploaded(true);
        return toResponse(file);
    }

    public void delete(Long attemptId, String token, Long fileId) {
        requireStorage();
        Attempt attempt = access.find(attemptId, token);
        AttemptAccess.checkCanAnswer(attempt, access.assignmentOf(attempt), clock.instant());
        AttemptFile file = findFile(attemptId, fileId);
        storage.delete(file.getObjectKey());
        fileRepository.delete(file);
    }

    @Transactional(readOnly = true)
    public List<AttemptFileResponse> list(Long attemptId) {
        return files(attemptId).stream().map(AttemptFileService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    List<AttemptFile> files(Long attemptId) {
        return fileRepository.findByAttemptIdAndUploadedTrueOrderById(attemptId);
    }

    List<Integer> positionsWithFiles(Long attemptId) {
        return files(attemptId).stream().map(AttemptFile::getPosition).distinct().toList();
    }

    /** Null when storage is not set up; the teacher then sees the file name without a link. */
    String downloadUrl(AttemptFile file) {
        return storage.enabled() ? storage.presignDownload(file.getObjectKey(), file.getFileName(), DOWNLOAD_URL_TTL)
                : null;
    }

    /**
     * Retention: files of deleted attempts (the database set their attempt to NULL) and uploads
     * that were never finished. The object goes first; if the bucket call fails, the row stays and
     * the next run tries again.
     */
    public int deleteOrphans() {
        if (!storage.enabled()) {
            return 0;
        }
        Instant abandonedBefore = clock.instant().minus(ABANDONED_AFTER);
        int deleted = 0;
        List<AttemptFile> batch;
        do {
            batch = fileRepository.findToDelete(abandonedBefore, Limit.of(CLEANUP_BATCH));
            for (AttemptFile file : batch) {
                storage.delete(file.getObjectKey());
            }
            fileRepository.deleteAllInBatch(batch);
            deleted += batch.size();
        } while (batch.size() == CLEANUP_BATCH);
        return deleted;
    }

    private AttemptFile findFile(Long attemptId, Long fileId) {
        return fileRepository.findById(fileId)
                .filter(f -> attemptId.equals(f.getAttemptId()))
                .orElseThrow(() -> ApiException.notFound("File not found"));
    }

    private void requireStorage() {
        if (!storage.enabled()) {
            throw ApiException.conflict("File upload is not set up on this server");
        }
    }

    /** Keeps only the name (some browsers send a path) and drops control characters. */
    static String cleanFileName(String name) {
        String base = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        String clean = base.replaceAll("\\p{Cntrl}", "").strip();
        return clean.isEmpty() ? "file" : clean;
    }

    private static AttemptFileResponse toResponse(AttemptFile file) {
        return new AttemptFileResponse(file.getId(), file.getPosition(), file.getFileName(), file.getContentType(),
                file.getSizeBytes());
    }
}

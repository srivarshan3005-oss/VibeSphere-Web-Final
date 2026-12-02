package com.vibesphere.api.upload;

import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.UUID;

/**
 * Authenticated image upload. Type is decided from the file's magic bytes (not from the client-supplied
 * content type or file name), the stored name is a random UUID, and size is capped at 5 MB.
 */
@RestController
@RequestMapping("/uploads")
public class UploadController {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Pattern STORED_NAME = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)$");
    private final Path dir;
    private final StoredUploadRepository uploads;
    private final UserRepository users;
    private final UploadAccess access;

    public UploadController(@Value("${app.upload.dir}") String uploadDir, StoredUploadRepository uploads, UserRepository users, UploadAccess access) throws IOException {
        this.dir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.uploads = uploads; this.users = users; this.access = access;
        Files.createDirectories(dir);
    }

    private AppUser optionalMe(Authentication a) {
        if (a == null || !a.isAuthenticated() || "anonymousUser".equals(a.getName())) return null;
        return users.findByEmailIgnoreCase(a.getName()).orElse(null);
    }

    /**
     * Authorised read. Public content is served (and cacheable) for anyone; anything else needs a bearer token and
     * access to the content, otherwise 404 so existence is not revealed.
     */
    @GetMapping("/{name}")
    public ResponseEntity<Resource> read(Authentication a, @PathVariable String name) {
        if (!STORED_NAME.matcher(name).matches()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        String mediaUrl = "/api/uploads/" + name;
        boolean isPublic = access.isPublic(mediaUrl);
        if (!isPublic && !access.canRead(name, mediaUrl, optionalMe(a))) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        Path file = dir.resolve(name).normalize();
        if (!file.startsWith(dir) || !Files.isRegularFile(file)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        String ext = name.substring(name.lastIndexOf('.') + 1);
        MediaType type = ext.equals("png") ? MediaType.IMAGE_PNG : ext.equals("webp") ? MediaType.parseMediaType("image/webp") : MediaType.IMAGE_JPEG;
        CacheControl cache = isPublic ? CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic() : CacheControl.noStore().cachePrivate();
        return ResponseEntity.ok().contentType(type).cacheControl(cache).body(new FileSystemResource(file));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> upload(Authentication a, @RequestParam("file") MultipartFile file) throws IOException {
        AppUser me = optionalMe(a);
        if (me == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in");
        if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No file was sent");
        if (file.getSize() > MAX_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "File is too large (max 5 MB)");
        byte[] head = new byte[12];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(head, 0, head.length);
        }
        String ext = detectExtension(head, n);
        if (ext == null) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG, PNG or WebP images are allowed");
        String name = UUID.randomUUID() + "." + ext;
        Path target = dir.resolve(name).normalize();
        if (!target.startsWith(dir)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name");
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        uploads.save(new StoredUpload(name, me.getId()));
        return Map.of("url", "/api/uploads/" + name, "size", file.getSize());
    }

    static String detectExtension(byte[] b, int n) {
        if (n >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "jpg";
        if (n >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G' && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) return "png";
        if (n >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        return null;
    }
}

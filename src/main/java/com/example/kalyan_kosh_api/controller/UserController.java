package com.example.kalyan_kosh_api.controller;

import com.example.kalyan_kosh_api.dto.PageResponse;
import com.example.kalyan_kosh_api.dto.RegisterRequest;
import com.example.kalyan_kosh_api.dto.UpdatePasswordRequest;
import com.example.kalyan_kosh_api.dto.UpdateUserRequest;
import com.example.kalyan_kosh_api.dto.UserResponse;
import com.example.kalyan_kosh_api.service.UserService;
import com.example.kalyan_kosh_api.service.TurnstileVerificationService;
import com.example.kalyan_kosh_api.dto.manager.ManagerAreaScope;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.kalyan_kosh_api.service.ManagerScopeService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.servlet.http.HttpServletResponse;
import com.example.kalyan_kosh_api.entity.Role;
import com.example.kalyan_kosh_api.service.SystemSettingService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.example.kalyan_kosh_api.entity.User;
import com.example.kalyan_kosh_api.repository.UserRepository;
import com.example.kalyan_kosh_api.service.ExportMobilePermissionService;
import com.example.kalyan_kosh_api.dto.UserLookupResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.example.kalyan_kosh_api.dto.PublicUserResponse;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {
private final SystemSettingService systemSettingService;
private final UserService userService;
private final TurnstileVerificationService turnstileVerificationService;
private final UserRepository userRepository;
private final ExportMobilePermissionService exportMobilePermissionService;
private final ManagerScopeService managerScopeService;
 public UserController(
        UserService userService,
        SystemSettingService systemSettingService,
        UserRepository userRepository,
        ExportMobilePermissionService exportMobilePermissionService,
        ManagerScopeService managerScopeService,
        TurnstileVerificationService turnstileVerificationService
) {
    this.userService = userService;
    this.turnstileVerificationService = turnstileVerificationService;
    this.systemSettingService = systemSettingService;
    this.userRepository = userRepository;
    this.managerScopeService = managerScopeService;
    this.exportMobilePermissionService = exportMobilePermissionService;
}

private User getCurrentUser() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    if (authentication == null || authentication.getName() == null) {
        throw new IllegalArgumentException("Unauthenticated user");
    }

    return userRepository.findById(authentication.getName())
            .orElseThrow(() -> new IllegalArgumentException("Current user not found"));
}

private Role getCurrentUserRole() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    if (authentication == null || authentication.getAuthorities() == null) {
        return null;
    }

    for (var authority : authentication.getAuthorities()) {
        String auth = authority.getAuthority();

        if (auth == null || !auth.startsWith("ROLE_") || "ROLE_ANONYMOUS".equals(auth)) {
            continue;
        }

        try {
            return Role.valueOf(auth);
        } catch (IllegalArgumentException ignored) {
        }
    }

    return null;
}   // REGISTER USER
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest req) {
        turnstileVerificationService.verifyRegistration(req.getCaptchaToken());
        try {
            UserResponse user = userService.register(req);
            return ResponseEntity.ok(user);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Registration failed: " + e.getMessage());
        }
    }
@GetMapping("/profile-field-locks")
public ResponseEntity<Map<String, Boolean>> getProfileFieldLocksForUser() {
    return ResponseEntity.ok(systemSettingService.getProfileFieldLockSettings());
}
    // GET USER BY ID
@GetMapping("/{id}")
public ResponseEntity<UserResponse> getUser(@PathVariable String id) {
    validateSelfAccess(id);
    return ResponseEntity.ok(userService.getUserById(id));
}

    // GET ALL USERS (without pagination)
    @GetMapping
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        List<UserResponse> users = userService.getAllUsers();
        return ResponseEntity.ok(users);
    }

@GetMapping("/lookup/filter")
public ResponseEntity<PageResponse<UserLookupResponse>> getUsersLookupFiltered(
        @RequestParam(required = false) String sambhagId,
        @RequestParam(required = false) String districtId,
        @RequestParam(required = false) String blockId,
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String mobile,
        @RequestParam(required = false) String userId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size) {

    PageResponse<UserLookupResponse> response = userService.getUsersLookupFiltered(
            sambhagId,
            districtId,
            blockId,
            name,
            mobile,
            userId,
            page,
            size
    );

    return ResponseEntity.ok(response);
}

private void validateSelfAccess(String requestedUserId) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    if (authentication == null
            || authentication.getName() == null
            || "anonymousUser".equals(authentication.getName())) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is not authenticated");
    }

    String loggedInUserId = authentication.getName();

    if (!loggedInUserId.equals(requestedUserId)) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can access only your own profile");
    }
}
    /**
     * GET ALL USERS WITH PAGINATION - 20 records per page by default
     * Sorted by insertion order (createdAt ASC)
     *
     * Usage: GET /api/users/paginated?page=0&size=20
     */
    @GetMapping("/paginated")
    public ResponseEntity<PageResponse<UserResponse>> getAllUsersPaginated(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageResponse<UserResponse> response = userService.getAllUsersPaginated(page, size);
        return ResponseEntity.ok(response);
    }
    private void validateExportAreaAccess(User currentUser,
                                      String sambhagId,
                                      String districtId,
                                      String blockId) {
    if (currentUser.getRole() == Role.ROLE_ADMIN ||
        currentUser.getRole() == Role.ROLE_SUPERADMIN) {
        return;
    }

    if (blockId != null && !blockId.isBlank()) {
        managerScopeService.validateBlockAccess(currentUser, UUID.fromString(blockId));
        return;
    }

    if (districtId != null && !districtId.isBlank()) {
        managerScopeService.validateDistrictAccess(currentUser, UUID.fromString(districtId));
        return;
    }

    if (sambhagId != null && !sambhagId.isBlank()) {
        managerScopeService.validateSambhagAccess(currentUser, UUID.fromString(sambhagId));
    }
}
@GetMapping("/export")
public void exportUsers(
        @RequestParam(required = false) String sambhagId,
        @RequestParam(required = false) String districtId,
        @RequestParam(required = false) String blockId,
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String mobile,
        @RequestParam(required = false) String userId,
        HttpServletResponse response) throws Exception {
User currentUser = getCurrentUser();
boolean includeMobile = exportMobilePermissionService.canExportMobileNumber(currentUser);
    String timestamp = java.time.LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));

   response.setContentType("text/csv; charset=UTF-8");
response.setCharacterEncoding("UTF-8");
    response.setHeader("Content-Disposition",
            "attachment; filename=our_member_list_" + timestamp + ".csv");

validateExportAreaAccess(currentUser, sambhagId, districtId, blockId);

ManagerAreaScope scope = managerScopeService.buildAreaScope(currentUser);

userService.exportUsersCsvScoped(
        sambhagId,
        districtId,
        blockId,
        name,
        mobile,
        userId,
        includeMobile,
        scope,
        response.getWriter()
);
}
    /**
     * GET ALL USERS WITH FILTERS AND PAGINATION
     *
     * Filters:
     * - sambhagId: Filter by Sambhag (Division) ID
     * - districtId: Filter by District ID
     * - blockId: Filter by Block ID
     * - name: Search by name or surname (partial match)
     * - mobile: Search by mobile number (partial match)
     * - userId: Search by user ID (partial match)
     *
     * Usage: GET /api/users/filter?sambhagId=1&districtId=2&blockId=3&name=राहुल&mobile=98765&userId=PMUMS&page=0&size=20
     */
   @GetMapping("/filter")
public ResponseEntity<?> getAllUsersFiltered(
        @RequestParam(required = false) String sambhagId,
        @RequestParam(required = false) String districtId,
        @RequestParam(required = false) String blockId,
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String mobile,
        @RequestParam(required = false) String userId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {

    Role currentRole = getCurrentUserRole();

    boolean isAdminOrManager =
            currentRole == Role.ROLE_SUPERADMIN
            || currentRole == Role.ROLE_ADMIN
            || currentRole == Role.ROLE_SAMBHAG_MANAGER
            || currentRole == Role.ROLE_DISTRICT_MANAGER
            || currentRole == Role.ROLE_BLOCK_MANAGER;

    if (isAdminOrManager) {
        PageResponse<UserResponse> response = userService.getAllUsersFiltered(
                sambhagId, districtId, blockId, name, mobile, userId, page, size
        );
        return ResponseEntity.ok(response);
    }

    PageResponse<PublicUserResponse> response = userService.getPublicUsersFiltered(
            sambhagId, districtId, blockId, name, mobile, userId, page, size
    );

    return ResponseEntity.ok(response);
}

    /**
 * GET PENDING PROFILE USERS WITH FILTERS AND PAGINATION
 *
 * Pending profile means important profile fields are incomplete/null.
 *
 * Filters:
 * - sambhagId: Filter by Sambhag (Division) ID
 * - districtId: Filter by District ID
 * - blockId: Filter by Block ID
 * - name: Search by name or surname (partial match)
 * - mobile: Search by mobile number (partial match)
 * - userId: Search by user ID (partial match)
 *
 * Usage: GET /api/users/pending-profiles/filter?sambhagId=1&districtId=2&blockId=3&name=राहुल&mobile=98765&userId=PMUMS&page=0&size=20
 */
@GetMapping("/pending-profiles/filter")
public ResponseEntity<PageResponse<UserResponse>> getPendingProfileUsersFiltered(
        @RequestParam(required = false) String sambhagId,
        @RequestParam(required = false) String districtId,
        @RequestParam(required = false) String blockId,
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String mobile,
        @RequestParam(required = false) String userId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {

    PageResponse<UserResponse> response = userService.getPendingProfileUsersFiltered(
            sambhagId, districtId, blockId, name, mobile, userId, page, size);

    return ResponseEntity.ok(response);
}
@GetMapping("/pending-profiles/export")
public void exportPendingProfiles(
        @RequestParam(required = false) String sambhagId,
        @RequestParam(required = false) String districtId,
        @RequestParam(required = false) String blockId,
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String mobile,
        @RequestParam(required = false) String userId,
        HttpServletResponse response) throws Exception {
User currentUser = getCurrentUser();
boolean includeMobile = exportMobilePermissionService.canExportMobileNumber(currentUser);
    String timestamp = java.time.LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));

  response.setContentType("text/csv; charset=UTF-8");
response.setCharacterEncoding("UTF-8");
    response.setHeader("Content-Disposition",
            "attachment; filename=not_profile_updated_list_" + timestamp + ".csv");

userService.exportPendingProfilesCsv(
        sambhagId, districtId, blockId, name, mobile, userId, includeMobile, response.getWriter()
);
}
    // UPDATE USER
   @PutMapping("/{id}")
public ResponseEntity<UserResponse> updateUser(
        @PathVariable String id,
        @RequestBody UpdateUserRequest req) {
    validateSelfAccess(id);

    User currentUser = getCurrentUser();

    /*
     * SuperAdmin should be able to update their own profile fields
     * even if profile locks are enabled from admin settings.
     */
    boolean bypassProfileLocks = currentUser.getRole() == Role.ROLE_SUPERADMIN;

    return ResponseEntity.ok(userService.updateUser(id, req, bypassProfileLocks));
}

    /**
     * UPDATE PASSWORD
     * Requires: currentPassword, newPassword, confirmPassword
     *
     * Usage: PUT /api/users/{id}/password
     *
     * Response: { "success": true, "message": "Password changed successfully" }
     */
    @PutMapping("/{id}/password")
    public ResponseEntity<?> updatePassword(
            @PathVariable String id,
            @Valid @RequestBody UpdatePasswordRequest req) {
        try {
            validateSelfAccess(id);
            userService.updatePassword(
                id,
                req.getCurrentPassword(),
                req.getNewPassword()
            );
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Password changed successfully"
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of(
                "success", false,
                "message", "Failed to update password: " + e.getMessage()
            ));
        }
    }
}

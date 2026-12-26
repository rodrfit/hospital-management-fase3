package br.com.hospitalmanagement.identity.api;

import br.com.hospitalmanagement.identity.api.dto.ChangePasswordRequest;
import br.com.hospitalmanagement.identity.api.dto.CreateUserRequest;
import br.com.hospitalmanagement.identity.api.dto.UserPageResponse;
import br.com.hospitalmanagement.identity.api.dto.UserResponse;
import br.com.hospitalmanagement.identity.api.dto.UserStatusRequest;
import br.com.hospitalmanagement.identity.application.UserManagementService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class UserController {

    private final UserManagementService userManagementService;

    public UserController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @PostMapping("/users")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse response = userManagementService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/users/" + response.id())).body(response);
    }

    @GetMapping("/users")
    public UserPageResponse list(@PageableDefault(size = 20, sort = "username") Pageable pageable) {
        return UserPageResponse.from(userManagementService.list(pageable));
    }

    @GetMapping("/users/{id}")
    public UserResponse get(@PathVariable UUID id) {
        return userManagementService.get(id);
    }

    @PatchMapping("/users/{id}/status")
    public UserResponse updateStatus(
            @PathVariable UUID id, @Valid @RequestBody UserStatusRequest request) {
        return userManagementService.updateStatus(id, request);
    }

    @PutMapping("/users/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @PathVariable UUID id, @Valid @RequestBody ChangePasswordRequest request) {
        userManagementService.changePassword(id, request);
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return userManagementService.getByUsername(authentication.getName());
    }
}

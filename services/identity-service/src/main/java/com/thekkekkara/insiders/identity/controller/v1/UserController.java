
package com.thekkekkara.insiders.identity.controller.v1;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.thekkekkara.insiders.identity.domain.User;
import com.thekkekkara.insiders.identity.dto.user.CreateUserRequest;
import com.thekkekkara.insiders.identity.dto.user.UserResponse;
import com.thekkekkara.insiders.identity.dto.user.UpdateUserRequest;
import com.thekkekkara.insiders.identity.dto.user.UpdateAccountStatusRequest;
import com.thekkekkara.insiders.identity.dto.user.ChangePasswordRequest;
import com.thekkekkara.insiders.identity.repository.mapper.UserRowMapper;
import com.thekkekkara.insiders.identity.service.UserService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

        private final UserService service;
        private final UserRowMapper mapper;

        public UserController(
                        UserService service,
                        UserRowMapper mapper) {
                this.service = service;
                this.mapper = mapper;
        }

        @PostMapping
        public ResponseEntity<UserResponse> createUser(
                        @Valid @RequestBody CreateUserRequest request) {

                User user = this.mapper.toDomain(request);
                User createdUser = this.service.createUser(user);
                UserResponse response = this.mapper.toResponse(createdUser);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(response);
        }

        @GetMapping("/me")
        public ResponseEntity<UserResponse> getCurrentUser() {
                return ResponseEntity.ok(this.mapper.toResponse(this.service.getCurrentUser()));
        }

        @PutMapping("/{userId}")
        public ResponseEntity<UserResponse> updateUser(
                        @PathVariable @Positive Long userId,
                        @Valid @RequestBody UpdateUserRequest request) {
                User user = this.mapper.toDomain(userId, request);
                return ResponseEntity.ok(this.mapper.toResponse(this.service.updateUser(user)));
        }

        @PutMapping("/{userId}/status")
        public ResponseEntity<UserResponse> updateAccountStatus(
                        @PathVariable @Positive Long userId,
                        @Valid @RequestBody UpdateAccountStatusRequest request) {
                return ResponseEntity.ok(this.mapper.toResponse(this.service.updateAccountStatus(userId,
                                request.enabledBoolean(), request.accountLockedBoolean())));
        }

        @PutMapping("/me/password")
        public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
                this.service.changeCurrentUserPassword(request.currentPasswordString(), request.newPasswordString());
                return ResponseEntity.noContent().build();
        }

        @GetMapping("/userId")
        public ResponseEntity<UserResponse> getUserById(
                        @RequestParam @Positive Long userId) {

                User user = this.service.getUserById(userId);
                UserResponse response = this.mapper.toResponse(user);

                return ResponseEntity
                                .status(HttpStatus.OK)
                                .body(response);
        }

        @GetMapping("/username")
        public ResponseEntity<UserResponse> getUserByUsername(
                        @RequestParam String usernameString) {

                User user = this.service.getUserByUsername(usernameString);
                UserResponse response = this.mapper.toResponse(user);

                return ResponseEntity
                                .status(HttpStatus.OK)
                                .body(response);
        }

        @GetMapping("/useremail")
        public ResponseEntity<UserResponse> getUserByEmail(
                        @RequestParam String emailString) {

                User user = this.service.getUserByEmail(emailString);
                UserResponse response = this.mapper.toResponse(user);

                return ResponseEntity
                                .status(HttpStatus.OK)
                                .body(response);
        }

        @DeleteMapping("/{userId}")
        public ResponseEntity<Void> deleteUserById(
                        @PathVariable @Positive Long userId) {

                this.service.deleteUserById(userId);

                return ResponseEntity
                                .status(HttpStatus.NO_CONTENT)
                                .build();
        }
}

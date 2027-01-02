package br.com.hospitalmanagement.identity.application;

import br.com.hospitalmanagement.identity.api.dto.ChangePasswordRequest;
import br.com.hospitalmanagement.identity.api.dto.CreateUserRequest;
import br.com.hospitalmanagement.identity.api.dto.UserResponse;
import br.com.hospitalmanagement.identity.api.dto.UserStatusRequest;
import br.com.hospitalmanagement.identity.domain.IdentityUser;
import br.com.hospitalmanagement.identity.domain.UserRole;
import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class UserManagementService {

    private final IdentityUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PatientAssociationClient patientAssociationClient;
    private final ProfessionalAssociationClient professionalAssociationClient;

    public UserManagementService(
            IdentityUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PatientAssociationClient patientAssociationClient,
            ProfessionalAssociationClient professionalAssociationClient) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.patientAssociationClient = patientAssociationClient;
        this.professionalAssociationClient = professionalAssociationClient;
    }

    public UserResponse create(CreateUserRequest request) {
        String username = normalizeUsername(request.username());
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username/email already exists.");
        }

        validateBcryptPassword(request.password());
        IdentityUser user = new IdentityUser(
                username, passwordEncoder.encode(request.password()), request.role(), true);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username/email already exists.");
        }

        if (user.getRole() == UserRole.PACIENTE) {
            patientAssociationClient.associate(user.getId(), username);
        } else if (request.professionalRegistrationNumber() != null) {
            if (user.getRole() != UserRole.MEDICO) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Only MEDICO accounts can be linked to a professional record.");
            }
            professionalAssociationClient.associate(user.getId(), request.professionalRegistrationNumber());
        }
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable pageable) {
        return userRepository.findAllByOrderByUsernameAsc(pageable).map(UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID id) {
        return UserResponse.from(findUser(id));
    }

    @Transactional(readOnly = true)
    public UserResponse getByUsername(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    public UserResponse updateStatus(UUID id, UserStatusRequest request) {
        IdentityUser user = findUser(id);
        user.setActive(request.active());
        return UserResponse.from(userRepository.save(user));
    }

    public void changePassword(UUID id, ChangePasswordRequest request) {
        validateBcryptPassword(request.newPassword());
        IdentityUser user = findUser(id);
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    private IdentityUser findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private void validateBcryptPassword(String password) {
        if (PasswordPolicy.exceedsBcryptLimit(password)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds the supported length.");
        }
    }
}

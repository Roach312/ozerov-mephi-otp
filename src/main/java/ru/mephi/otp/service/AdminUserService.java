package ru.mephi.otp.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import ru.mephi.otp.dao.UserDao;
import ru.mephi.otp.dto.UserResponse;
import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Role;
import ru.mephi.otp.model.User;

@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private final UserDao userDao;

    public AdminUserService(UserDao userDao) {
        this.userDao = userDao;
    }

    public List<UserResponse> listNonAdmins() {
        return userDao.findAllExcludingAdmins().stream()
                .map(UserResponse::from)
                .toList();
    }

    public void deleteUser(Long id) {
        User user = userDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found: " + id));
        if (user.getRole() == Role.ADMIN) {
            throw ApiException.badRequest("Administrator accounts cannot be deleted");
        }
        // ON DELETE CASCADE removes the user's OTP codes as well.
        userDao.deleteById(id);
        log.info("Deleted user '{}' (id={}) and their OTP codes", user.getUsername(), id);
    }
}

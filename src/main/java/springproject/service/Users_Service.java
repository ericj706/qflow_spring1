package springproject.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import springproject.model.dto.Users_Dto;
import springproject.model.entity.Users_Entity;
import springproject.model.repository.Users_Repository;

@Service 
@RequiredArgsConstructor
public class Users_Service {
    private final Users_Repository ur;

    // 전체조회
    @Transactional(readOnly = true)
    public List<Users_Dto> findAll(){
        return ur.findAll().stream()    
            .map(Users_Dto::from)
            .toList();
    }

    // 단건조회
    @Transactional(readOnly = true)
    public Users_Dto findOne(Integer userId) {
        return ur.findById(userId)
                .map(Users_Dto::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 유저 ID"));
    }

    //로그인
    @Transactional(readOnly = true)
    public Users_Dto login(Integer userId, String password, jakarta.servlet.http.HttpSession session) {
        if (userId == null || userId <= 0 || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("사원 번호와 비밀번호를 입력해 주세요.");
        }
        // 1. React가 전달하는 사원 번호로 사용자 조회
        Users_Entity user = ur.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 사원 번호입니다."));
        if (user.getIsActive() == null || !user.getIsActive()) {
            throw new IllegalStateException("활성화되지 않은 계정입니다. 관리자에게 문의하세요.");
        }
        if (user.getPasswordHash() == null || !user.getPasswordHash().equals(password)) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }
        session.setAttribute("LOGIN_USER_ID", user.getUserId());
        session.setAttribute("LOGIN_USER_NAME", user.getUserName());
        session.setAttribute("LOGIN_USER_ROLE", user.getRole());

        // 5. 민감정보가 제외된 기존 Users_Dto 반환
        return Users_Dto.from(user);
    }
}

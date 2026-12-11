package com.example.student.service;

import com.example.student.dto.AccountDTO;
import com.example.student.vo.AccountVO;
import com.example.student.vo.PageResult;

public interface AccountService {

    PageResult<AccountVO> pageQuery(long page, long size, String keyword, String role, Integer status);

    AccountVO create(AccountDTO dto);

    AccountVO update(Long id, AccountDTO dto);

    /** 启用 / 停用账号。 */
    void setStatus(Long id, Integer status);

    /** 重置密码（仅 ADMIN），重置后旧令牌失效。 */
    void resetPassword(Long id, String newPassword);
}

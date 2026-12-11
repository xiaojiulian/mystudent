package com.example.student.service;

import com.example.student.dto.AnnouncementDTO;
import com.example.student.vo.AnnouncementVO;
import com.example.student.vo.PageResult;

public interface AnnouncementService {

    PageResult<AnnouncementVO> pageQuery(long page, long size, String keyword, Integer status);

    AnnouncementVO detail(Long id);

    AnnouncementVO create(AnnouncementDTO dto);

    AnnouncementVO update(Long id, AnnouncementDTO dto);

    /** 撤回（发布者本人或管理员）。 */
    void retract(Long id);

    /** 标记当前用户已读。 */
    void markRead(Long id);

    /** 已读统计（发布者本人或管理员）。 */
    AnnouncementVO readStats(Long id);
}

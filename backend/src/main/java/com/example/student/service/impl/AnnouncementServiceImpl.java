package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.student.dto.AnnouncementDTO;
import com.example.student.entity.Announcement;
import com.example.student.entity.AnnouncementRead;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.AnnouncementMapper;
import com.example.student.mapper.AnnouncementReadMapper;
import com.example.student.security.UserContext;
import com.example.student.service.AnnouncementService;
import com.example.student.util.DictUtil;
import com.example.student.vo.AnnouncementVO;
import com.example.student.vo.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AnnouncementServiceImpl implements AnnouncementService {

    private static final int STATUS_PUBLISHED = 1;
    private static final int STATUS_RETRACTED = 0;

    private final AnnouncementMapper announcementMapper;
    private final AnnouncementReadMapper announcementReadMapper;

    public AnnouncementServiceImpl(AnnouncementMapper announcementMapper,
                                   AnnouncementReadMapper announcementReadMapper) {
        this.announcementMapper = announcementMapper;
        this.announcementReadMapper = announcementReadMapper;
    }

    @Override
    public PageResult<AnnouncementVO> pageQuery(long page, long size, String keyword, Integer status) {
        boolean publisherView = UserContext.isAdmin() || UserContext.isTeacher();
        Integer effectiveStatus = publisherView ? status : STATUS_PUBLISHED;
        Page<Announcement> result = announcementMapper.selectPage(new Page<>(page, size),
                Wrappers.<Announcement>lambdaQuery()
                        .like(StringUtils.hasText(keyword), Announcement::getTitle, keyword)
                        .eq(effectiveStatus != null, Announcement::getStatus, effectiveStatus)
                        .orderByDesc(Announcement::getPublishedAt)
                        .orderByDesc(Announcement::getId));
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    @Override
    public AnnouncementVO detail(Long id) {
        Announcement announcement = announcementMapper.selectById(id);
        if (announcement == null) {
            throw new BusinessException(404, "公告不存在");
        }
        if (announcement.getStatus() == null || announcement.getStatus() != STATUS_PUBLISHED) {
            if (!canManage(announcement)) {
                throw new BusinessException(404, "公告不存在");
            }
        }
        return toVOList(List.of(announcement)).get(0);
    }

    @Override
    @Transactional
    public AnnouncementVO create(AnnouncementDTO dto) {
        UserContext.requireAnyOf(UserContext.ADMIN, UserContext.TEACHER);
        Announcement announcement = new Announcement();
        announcement.setTitle(dto.title());
        announcement.setContent(dto.content());
        announcement.setPublisherId(UserContext.getUserId());
        announcement.setPublisherName(UserContext.get() == null ? null : UserContext.get().realName());
        announcement.setPublishedAt(LocalDateTime.now());
        announcement.setStatus(STATUS_PUBLISHED);
        announcementMapper.insert(announcement);
        return toVOList(List.of(announcement)).get(0);
    }

    @Override
    @Transactional
    public AnnouncementVO update(Long id, AnnouncementDTO dto) {
        Announcement announcement = requireManageable(id);
        announcement.setTitle(dto.title());
        announcement.setContent(dto.content());
        announcementMapper.updateById(announcement);
        return toVOList(List.of(announcement)).get(0);
    }

    @Override
    @Transactional
    public void retract(Long id) {
        Announcement announcement = requireManageable(id);
        announcement.setStatus(STATUS_RETRACTED);
        announcementMapper.updateById(announcement);
    }

    @Override
    @Transactional
    public void markRead(Long id) {
        Announcement announcement = announcementMapper.selectById(id);
        if (announcement == null || announcement.getStatus() == null
                || announcement.getStatus() != STATUS_PUBLISHED) {
            throw new BusinessException(404, "公告不存在");
        }
        Long userId = UserContext.getUserId();
        long exists = announcementReadMapper.selectCount(Wrappers.<AnnouncementRead>lambdaQuery()
                .eq(AnnouncementRead::getAnnouncementId, id)
                .eq(AnnouncementRead::getUserId, userId));
        if (exists > 0) {
            return;
        }
        AnnouncementRead read = new AnnouncementRead();
        read.setAnnouncementId(id);
        read.setUserId(userId);
        read.setReadAt(LocalDateTime.now());
        announcementReadMapper.insert(read);
    }

    @Override
    public AnnouncementVO readStats(Long id) {
        Announcement announcement = requireManageable(id);
        return toVOList(List.of(announcement)).get(0);
    }

    private Announcement requireManageable(Long id) {
        Announcement announcement = announcementMapper.selectById(id);
        if (announcement == null) {
            throw new BusinessException(404, "公告不存在");
        }
        if (!canManage(announcement)) {
            throw new BusinessException(403, "仅发布者本人或管理员可操作该公告");
        }
        return announcement;
    }

    private boolean canManage(Announcement announcement) {
        if (UserContext.isAdmin()) {
            return true;
        }
        return UserContext.isTeacher() && UserContext.getUserId().equals(announcement.getPublisherId());
    }

    private List<AnnouncementVO> toVOList(List<Announcement> announcements) {
        if (announcements.isEmpty()) {
            return List.of();
        }
        Long userId = UserContext.getUserId();
        List<Long> ids = announcements.stream().map(Announcement::getId).toList();
        Set<Long> readIds = new HashSet<>();
        if (userId != null) {
            for (AnnouncementRead read : announcementReadMapper.selectList(
                    Wrappers.<AnnouncementRead>lambdaQuery()
                            .in(AnnouncementRead::getAnnouncementId, ids)
                            .eq(AnnouncementRead::getUserId, userId))) {
                readIds.add(read.getAnnouncementId());
            }
        }
        return announcements.stream().map(announcement -> new AnnouncementVO(
                announcement.getId(),
                announcement.getTitle(),
                announcement.getContent(),
                announcement.getPublisherId(),
                announcement.getPublisherName(),
                announcement.getPublishedAt(),
                announcement.getStatus(),
                DictUtil.announcementStatus(announcement.getStatus()),
                readIds.contains(announcement.getId()),
                announcementReadMapper.selectCount(Wrappers.<AnnouncementRead>lambdaQuery()
                        .eq(AnnouncementRead::getAnnouncementId, announcement.getId()))
        )).collect(Collectors.toList());
    }
}

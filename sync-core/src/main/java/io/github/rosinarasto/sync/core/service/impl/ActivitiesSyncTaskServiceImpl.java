package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncConfigEntity;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncConfigRepository;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Default {@link ActivitiesSyncTaskService} implementation.
 */
@Service
public class ActivitiesSyncTaskServiceImpl implements ActivitiesSyncTaskService {

    private final ActivitiesSyncConfigRepository activitiesSyncConfigRepository;
    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;

    public ActivitiesSyncTaskServiceImpl(
            ActivitiesSyncConfigRepository activitiesSyncConfigRepository,
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository
    ) {
        this.activitiesSyncConfigRepository = activitiesSyncConfigRepository;
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
    }

    @Override
    public void initActivitiesSyncTask(String subjectId) {
        activitiesSyncTaskStatusRepository.save(new ActivitiesSyncTaskStatusEntity(subjectId));
        activitiesSyncConfigRepository.save(new ActivitiesSyncConfigEntity(subjectId));
    }

    @Override
    public List<String> setManualBoost(int days, boolean isUpdate) {
        var tasks = activitiesSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> task.setManualBoost(task.getManualBoost() + 1));

        activitiesSyncTaskStatusRepository.saveAll(tasks);

        var subjectIds = tasks.stream().map(task -> task.getId().getSubjectId()).toList();

        var activityParams = activitiesSyncConfigRepository.findAllById(subjectIds);

        activityParams.forEach(
                activityParam -> {
                    activityParam.setUpdate(isUpdate);
                    activityParam.setDays(days);
                }
        );

        activitiesSyncConfigRepository.saveAll(activityParams);

        return subjectIds;

    }

    @Override
    public void setManualBoostForSubject(String subjectId, int days, boolean isUpdate) {
        var task = activitiesSyncTaskStatusRepository.findBySubjectId(subjectId).orElseThrow();
        task.setManualBoost(task.getManualBoost() + 1);

        activitiesSyncTaskStatusRepository.save(task);

        var activityParams = activitiesSyncConfigRepository.findById(subjectId).orElseThrow();

        activityParams.setUpdate(isUpdate);
        activityParams.setDays(days);

        activitiesSyncConfigRepository.save(activityParams);
    }
}

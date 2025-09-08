package com.example.ssmtestapp.adapter.persistence.request;

import com.example.ssmtestapp.app.api.request.repo.RequestRepository;
import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
@Repository
public class RequestJpaRepositoryAdapter implements RequestRepository {
    private final RequestJpaRepository requestJpaRepository;

    @Override
    public Request save(Request request) {
        return requestJpaRepository.save(request);
    }

    @Override
    public Optional<Request> findById(String id) {
        return requestJpaRepository.findById(id);
    }

    @Override
    public void deleteById(String id) {
        requestJpaRepository.deleteById(id);
    }

    @Override
    public List<Request> findAllByStatus(Collection<RequestStatus> requestStatuses) {
        return requestJpaRepository.findByRqStatusIn(requestStatuses);
    }
}

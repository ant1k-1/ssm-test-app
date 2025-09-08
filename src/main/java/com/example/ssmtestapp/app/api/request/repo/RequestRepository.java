package com.example.ssmtestapp.app.api.request.repo;

import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RequestRepository {
    Request save(Request request);
    Optional<Request> findById(String id);
    void deleteById(String id);
    List<Request> findAllByStatus(Collection<RequestStatus> requestStatuses);
}

package com.example.ssmtestapp.adapter.persistence.request;

import com.example.ssmtestapp.domain.request.RequestStatus;
import com.example.ssmtestapp.domain.request.repo.Request;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface RequestJpaRepository extends JpaRepository<Request, String> {
    List<Request> findByRqStatusIn(Collection<RequestStatus> rqStatuses);
}

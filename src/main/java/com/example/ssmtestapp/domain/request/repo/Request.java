package com.example.ssmtestapp.domain.request.repo;

import com.example.ssmtestapp.domain.request.RequestResult;
import com.example.ssmtestapp.domain.request.RequestStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
@Entity
@Table(name = "request")
public class Request {
    @Id
    private String rqId;
    private String clientId;
    private String dealType;
    private String dealStage;
    @Enumerated(EnumType.STRING)
    private RequestStatus rqStatus;
    @Enumerated(EnumType.STRING)
    private RequestResult result;
    @Lob
    @Column(columnDefinition = "CLOB")
    private String context;
}

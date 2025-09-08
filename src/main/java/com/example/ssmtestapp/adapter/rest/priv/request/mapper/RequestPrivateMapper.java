package com.example.ssmtestapp.adapter.rest.priv.request.mapper;

import com.example.ssmtestapp.adapter.rest.priv.request.dto.RequestDto;
import com.example.ssmtestapp.domain.request.RequestContext;
import com.example.ssmtestapp.domain.request.repo.Request;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface RequestPrivateMapper {
    Request toDomain(RequestDto dto);
    RequestContext toRequestContext(RequestDto dto);
}

package com.example.ssmtestapp.adapter.rest.priv.request;

import com.example.ssmtestapp.adapter.rest.priv.request.dto.RequestDto;
import com.example.ssmtestapp.adapter.rest.priv.request.dto.ResponseDto;
import com.example.ssmtestapp.adapter.rest.priv.request.mapper.RequestPrivateMapper;
import com.example.ssmtestapp.app.api.deal.StartNewDealMachineInbound;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/handler")
@RequiredArgsConstructor
public class RequestPrivateController {
    private final StartNewDealMachineInbound startNewDealMachineInbound;
    private final RequestPrivateMapper requestPrivateMapper;

    @PostMapping("/start")
    public ResponseEntity<ResponseDto> start(
        @RequestHeader("serviceName") @Validated @Pattern(regexp = "sbrf", message = "Запрашиваемая система не поддерживается") String serviceName,
        @RequestBody @Valid RequestDto requestDto
    ) {
        startNewDealMachineInbound.execute(requestPrivateMapper.toDomain(requestDto), requestPrivateMapper.toRequestContext(requestDto));
        return ResponseEntity.ok().body(new ResponseDto("OK", null, null));
    }
}

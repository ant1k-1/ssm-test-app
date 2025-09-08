package com.example.ssmtestapp.domain.creditcard;

import com.example.ssmtestapp.domain.deal.DealEvent;

public enum CreditCardEvent implements DealEvent {
    START_CREDIT_CARD,
    BKI_OK,
    BKI_FAIL,
    DATA_OK,
    DATA_FAIL,
    CALCULATE_DONE,
    DECIDE_DONE,
    FINISH
}

package com.example.ssmtestapp.domain.creditcard;

import com.example.ssmtestapp.domain.deal.DealState;

public enum CreditCardState implements DealState {
    BKI_CHECK,
    DEAL_DATA,
    CALCULATE_LIMIT,
    DECIDE,
    SEND_RESULT
}

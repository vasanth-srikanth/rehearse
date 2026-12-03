package com.vasan.rehearse.sample.order;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class Wallet {

    @Id
    private Long id;              // seeded as 1

    private BigDecimal balance;

    @Version
    private long version;

    protected Wallet() {}

    public Wallet(Long id, BigDecimal balance) {
        this.id = id;
        this.balance = balance;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }
}
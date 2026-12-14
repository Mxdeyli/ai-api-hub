package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "vouchers")
public class Voucher {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "code", length = 50)
    public String code;
    @Column(name = "amount")
    public long amount;
    @Column(name = "used_by")
    public Long usedBy;
    @Column(name = "used_at")
    public java.time.LocalDateTime usedAt;
    @Column(name = "created_at")
    public java.time.LocalDateTime createdAt;
}

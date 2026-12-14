package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "credits")
public class Credit {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "user_id")
    public long userId;
    @Column(name = "amount")
    public long amount;
    @Column(name = "reason", length = 100)
    public String reason;
    @Column(name = "created_at")
    public java.time.LocalDateTime createdAt;
}

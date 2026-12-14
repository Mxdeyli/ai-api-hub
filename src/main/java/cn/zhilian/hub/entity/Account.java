package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "accounts")
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "username", length = 40)
    public String username;
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "password_hash", length = 80)
    public String passwordHash;
    @Column(name = "role", length = 12)
    public String role;
    @Column(name = "enabled")
    public boolean enabled;
    @Column(name = "balance")
    public long balance;
    @Column(name = "spent")
    public long spent;
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "revision")
    public int revision;
    @Column(name = "created_at")
    public java.time.LocalDateTime createdAt;
}

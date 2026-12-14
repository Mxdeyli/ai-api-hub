package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "api_keys")
public class ApiKey {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "user_id")
    public long userId;
    @Column(name = "name", length = 60)
    public String name;
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "digest", length = 64)
    public String digest;
    @Column(name = "masked", length = 30)
    public String masked;
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "ciphertext", length = 512)
    public String ciphertext;
    @Column(name = "expires_at")
    public java.time.LocalDateTime expiresAt;
    @Column(name = "quota")
    public long quota;
    @Column(name = "spent")
    public long spent;
    @Column(name = "models", length = 1000)
    public String models;
    @Column(name = "enabled")
    public boolean enabled;
    @Column(name = "deleted")
    public boolean deleted;
    @Column(name = "created_at")
    public java.time.LocalDateTime createdAt;
}

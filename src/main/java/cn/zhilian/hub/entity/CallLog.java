package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "call_logs")
public class CallLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "user_id")
    public long userId;
    @Column(name = "key_id")
    public long keyId;
    @Column(name = "channel_id")
    public Long channelId;
    @Column(name = "model", length = 100)
    public String model;
    @Column(name = "trace", length = 64)
    public String trace;
    @Column(name = "status")
    public int status;
    @Column(name = "prompt_tokens")
    public long promptTokens;
    @Column(name = "completion_tokens")
    public long completionTokens;
    @Column(name = "cost")
    public long cost;
    @Column(name = "latency")
    public long latency;
    @Column(name = "detail", length = 240)
    public String detail;
    @Column(name = "created_at")
    public java.time.LocalDateTime createdAt;
}

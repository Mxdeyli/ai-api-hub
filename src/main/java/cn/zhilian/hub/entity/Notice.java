package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "notices")
public class Notice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "title", length = 80)
    public String title;
    @Column(name = "body", length = 2000)
    public String body;
    @Column(name = "published")
    public boolean published;
    @Column(name = "updated_at")
    public java.time.LocalDateTime updatedAt;
}

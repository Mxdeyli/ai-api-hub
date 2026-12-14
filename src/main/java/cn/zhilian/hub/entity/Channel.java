package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "channels")
public class Channel {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "name", length = 60)
    public String name;
    @Column(name = "kind", length = 20)
    public String kind;
    @Column(name = "base_url", length = 512)
    public String baseUrl;
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "ciphertext", length = 2048)
    public String ciphertext;
    @Column(name = "masked", length = 30)
    public String masked;
    @Column(name = "models", length = 1000)
    public String models;
    @Column(name = "priority")
    public int priority;
    @Column(name = "weight")
    public int weight;
    @Column(name = "enabled")
    public boolean enabled;
}

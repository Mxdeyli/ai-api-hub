package cn.zhilian.hub.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "ai_models")
public class AiModel {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;
    @Column(name = "code", length = 100)
    public String code;
    @Column(name = "name", length = 100)
    public String name;
    @Column(name = "vendor", length = 40)
    public String vendor;
    @Column(name = "context_size")
    public int contextSize;
    @Column(name = "input_rate")
    public int inputRate;
    @Column(name = "output_rate")
    public int outputRate;
    @Column(name = "tags", length = 200)
    public String tags;
    @Column(name = "enabled")
    public boolean enabled;
}

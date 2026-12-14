package cn.zhilian.hub.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public final class Requests {
    private Requests() {}
    public record Login(@NotBlank @Pattern(regexp="[a-zA-Z0-9_]{3,32}") String username,
                        @NotBlank @Size(min=8,max=64) String password) {}
    public record Password(@NotBlank String oldPassword,@NotBlank @Size(min=8,max=64) String password) {}
    public record KeyForm(@NotBlank @Size(max=60) String name, LocalDateTime expiresAt,
                          @Min(0) @Max(9000000000000L) long quota,
                          @NotNull @Size(max=1000) String models, boolean enabled) {}
    public record ChannelForm(@NotBlank @Size(max=60) String name,
                              @NotBlank @Pattern(regexp="MOCK_DEMO|REAL_OPENAI") String kind,
                              @NotNull @Size(max=512) String baseUrl,
                              @Size(max=1200) String apiKey,@NotBlank @Size(max=1000) String models,
                              @Min(0) @Max(9999) int priority,@Min(1) @Max(10000) int weight, boolean enabled) {}
    public record Adjustment(@Min(-1000000000) @Max(1000000000) long amount) {}
    public record Toggle(@NotNull Boolean enabled) {}
    public record Batch(@Min(1) @Max(100) int count,@Min(1) @Max(1000000000) long amount) {}
    public record Redeem(@NotBlank @Size(max=50) String code) {}
    public record Announcement(@NotBlank @Size(max=80) String title,@NotBlank @Size(max=2000) String body,boolean published) {}
}

package cn.zhilian.hub.controller;

import cn.zhilian.hub.common.Result;
import cn.zhilian.hub.dto.Requests.*;
import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.repository.*;
import cn.zhilian.hub.service.*;
import jakarta.validation.Valid;
import jakarta.persistence.criteria.Predicate;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.*;
import java.time.*;
import java.util.*;
import static cn.zhilian.hub.common.Result.ok;
import static cn.zhilian.hub.common.BizException.require;

@RestController
@RequestMapping("/api")
public record ConsoleController(KeyService keys,ApiKeyRepository tokens,CallLogRepository logs,
                                BillingService billing,CreditRepository credits) {
    @GetMapping("/keys") public Result<?> list(@RequestAttribute Account user) {
        return ok(tokens.findByUserIdAndDeletedFalseOrderByIdDesc(user.id));
    }
    @PostMapping("/keys") public Result<?> create(@RequestAttribute Account user,@Valid @RequestBody KeyForm form) {
        return ok(keys.save(user.id,null,form));
    }
    @PutMapping("/keys/{id}") public Result<?> edit(@RequestAttribute Account user,@PathVariable long id,
                                                    @Valid @RequestBody KeyForm form) {
        return ok(keys.save(user.id,id,form));
    }
    @DeleteMapping("/keys/{id}") public Result<?> remove(@RequestAttribute Account user,@PathVariable long id) {
        keys.delete(user.id,id);
        return ok(null);
    }
    @PostMapping("/keys/{id}/reveal") public Result<?> reveal(@RequestAttribute Account user,@PathVariable long id) {
        return ok(keys.reveal(user.id,id));
    }
    @GetMapping("/keys/{id}/stats") public Result<?> stats(@RequestAttribute Account user,@PathVariable long id) {
        ApiKey key=keys.owned(user.id,id);
        return ok(Map.of("spent",key.spent,"requests",logs.countByKeyId(id)));
    }
    @GetMapping("/dashboard") public Result<?> dashboard(@RequestAttribute Account user) {
        LocalDate today=LocalDate.now();
        var recent=logs.findByUserIdAndCreatedAtGreaterThanEqual(user.id,today.minusDays(6).atStartOfDay());
        long[] counts=new long[7],usage=new long[7];
        Map<String,Long> models=new LinkedHashMap<>();
        List<String> dates=new ArrayList<>();
        for(int i=6;i>=0;i--) dates.add(today.minusDays(i).toString().substring(5));
        for(CallLog r:recent) {
            int i=dates.indexOf(r.createdAt.toLocalDate().toString().substring(5));
            if(i<0) continue;
            counts[i]++;
            usage[i]+=r.promptTokens+r.completionTokens;
            models.merge(r.model,1L,Long::sum);
        }
        long average=Math.round(recent.stream().mapToLong(r->r.latency).average().orElse(0));
        return ok(Map.of("dates",dates,"counts",counts,"usage",usage,"models",models,"average",average));
    }

    @GetMapping("/logs") public Result<?> search(@RequestAttribute Account user,
            @RequestParam(required=false) String model,@RequestParam(required=false) Long keyId,
            @RequestParam(required=false) Integer status,@RequestParam(required=false) LocalDate from,
            @RequestParam(required=false) LocalDate to,@RequestParam(defaultValue="1") int page) {
        require(page>0 && page<10000000 && (from==null || to==null || !to.isBefore(from)),400,"页码或日期范围无效");
        var rows=logs.findAll((root,q,cb)->{
            var terms=new ArrayList<Predicate>();
            terms.add(cb.equal(root.get("userId"),user.id));
            if(model!=null && !model.isBlank()) terms.add(cb.equal(root.get("model"),model));
            if(keyId!=null) terms.add(cb.equal(root.get("keyId"),keyId));
            if(status!=null) terms.add(cb.equal(root.get("status"),status));
            if(from!=null) terms.add(cb.greaterThanOrEqualTo(root.get("createdAt"),from.atStartOfDay()));
            if(to!=null) terms.add(cb.lessThan(root.get("createdAt"),to.plusDays(1).atStartOfDay()));
            return cb.and(terms.toArray(Predicate[]::new));
        },PageRequest.of(page-1,10,Sort.by("id").descending()));
        return ok(Map.of("items",rows.getContent(),"total",rows.getTotalElements()));
    }
    @GetMapping("/credits") public Result<?> history(@RequestAttribute Account user) {
        return ok(credits.findByUserIdOrderByIdDesc(user.id));
    }
    @PostMapping("/redeem") public Result<?> redeem(@RequestAttribute Account user,@Valid @RequestBody Redeem input) {
        billing.redeem(user.id,input.code().trim());
        return ok(null);
    }
}

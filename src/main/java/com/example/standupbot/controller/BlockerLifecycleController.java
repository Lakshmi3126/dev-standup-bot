package com.example.standupbot.controller;
import com.example.standupbot.dto.BlockerLifecycleDtos.*; import com.example.standupbot.dto.BlockerResponse; import com.example.standupbot.service.BlockerLifecycleService; import jakarta.validation.Valid; import java.util.List; import org.springframework.http.ResponseEntity; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api") public class BlockerLifecycleController { private final BlockerLifecycleService service; public BlockerLifecycleController(BlockerLifecycleService s){service=s;}
 @PostMapping("/teams/{teamId}/blockers/{blockerId}/assign") public ResponseEntity<LifecycleResponse> assign(@PathVariable Long teamId,@PathVariable Long blockerId,@Valid @RequestBody AssignRequest r){return ResponseEntity.ok(service.assign(teamId,blockerId,r));}
 @PutMapping("/blockers/{blockerId}/status") public LifecycleResponse status(@PathVariable Long blockerId,@Valid @RequestBody StatusRequest r){return service.status(blockerId,r);}
 @PostMapping("/blockers/{blockerId}/comments") public ResponseEntity<CommentResponse> comment(@PathVariable Long blockerId,@Valid @RequestBody CommentRequest r){return ResponseEntity.ok(service.addComment(blockerId,r));}
 @GetMapping("/blockers/{blockerId}/comments") public List<CommentResponse> comments(@PathVariable Long blockerId){return service.getComments(blockerId);}
 @PutMapping("/blockers/{blockerId}/deadline") public LifecycleResponse deadline(@PathVariable Long blockerId,@Valid @RequestBody DeadlineRequest r){return service.deadline(blockerId,r);}
 @GetMapping("/blockers/{blockerId}/history") public List<HistoryResponse> history(@PathVariable Long blockerId){return service.history(blockerId);}
 @PostMapping("/blockers/{blockerId}/resolve") public LifecycleResponse resolve(@PathVariable Long blockerId,@Valid @RequestBody ResolveRequest r){return service.resolve(blockerId,r);}
 @GetMapping("/teams/{teamId}/blockers/assigned/{memberId}") public List<BlockerResponse> assigned(@PathVariable Long teamId,@PathVariable Long memberId){return service.assigned(teamId,memberId);}
 @GetMapping("/teams/{teamId}/blockers/overdue") public List<BlockerResponse> overdue(@PathVariable Long teamId){return service.overdue(teamId);}
}

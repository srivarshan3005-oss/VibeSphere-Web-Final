package com.vibesphere.api.safety;
import com.vibesphere.api.comment.CommentRepository;
import com.vibesphere.api.post.PostRepository;
import com.vibesphere.api.user.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
@RestController @RequestMapping("/safety")
public class SafetyController {
 public record CreateReport(@Pattern(regexp="USER|POST|COMMENT|MESSAGE") String targetType,@NotNull Long targetId,@NotBlank @Size(max=100) String reason,@Size(max=1000) String details){}
 private final UserRepository users;private final ReportRepository reports;private final BlockRepository blocks;private final FollowRepository follows;private final PostRepository posts;private final CommentRepository comments;
 public SafetyController(UserRepository users,ReportRepository reports,BlockRepository blocks,FollowRepository follows,PostRepository posts,CommentRepository comments){this.users=users;this.reports=reports;this.blocks=blocks;this.follows=follows;this.posts=posts;this.comments=comments;}
 /** Reports must point at something that exists, may not target yourself, and an open duplicate is rejected. */
 @PostMapping("/reports") @ResponseStatus(HttpStatus.CREATED)
 public Map<String,Object> report(Authentication a,@Valid @RequestBody CreateReport r){
  AppUser u=users.findByEmailIgnoreCase(a.getName()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please sign in"));
  boolean exists=switch(r.targetType()){
   case "USER"->{if(u.getId().equals(r.targetId()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"You cannot report yourself");yield users.existsById(r.targetId());}
   case "POST"->posts.existsById(r.targetId());
   case "COMMENT"->comments.existsById(r.targetId());
   default->throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Reporting messages is not supported yet");
  };
  if(!exists)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"The item you are reporting was not found");
  if(reports.existsByReporter_IdAndTargetTypeAndTargetIdAndStatus(u.getId(),r.targetType(),r.targetId(),"OPEN"))throw new ResponseStatusException(HttpStatus.CONFLICT,"You already reported this and it is still being reviewed");
  Report saved=reports.save(new Report(u,r.targetType(),r.targetId(),r.reason().trim(),r.details()));
  return Map.of("id",saved.getId(),"status",saved.getStatus(),"createdAt",saved.getCreatedAt());
 }
 /** Toggles a block. Blocking also removes follows in both directions so the two accounts are fully separated. */
 @PostMapping("/blocks/{userId}") @Transactional
 public Map<String,Object> block(Authentication a,@PathVariable Long userId){
  AppUser u=users.findByEmailIgnoreCase(a.getName()).orElseThrow();
  if(u.getId().equals(userId))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Cannot block yourself");
  if(!users.existsById(userId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"User not found");
  Block.Key key=new Block.Key();key.blockerId=u.getId();key.blockedId=userId;
  boolean blocked;
  if(blocks.existsById(key)){blocks.deleteById(key);blocked=false;}
  else{blocks.save(new Block(u.getId(),userId));follows.deleteByFollowerIdAndFollowedId(u.getId(),userId);follows.deleteByFollowerIdAndFollowedId(userId,u.getId());blocked=true;}
  return Map.of("blocked",blocked,"userId",userId);
 }
}

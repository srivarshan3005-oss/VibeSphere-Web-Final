package com.vibesphere.api.auth;
import com.vibesphere.api.security.RateLimitService;
import com.vibesphere.api.security.RoleService;
import com.vibesphere.api.user.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.Map;
@RestController @RequestMapping("/auth")
public class AuthController {
 public record RegisterRequest(@NotBlank @Pattern(regexp="[A-Za-z0-9_]{3,30}") String username,@NotBlank @Size(max=80) String displayName,@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(min=8,max=72) String password){}
 public record LoginRequest(@NotBlank @Email String email,@NotBlank String password){}
 public record RefreshRequest(@NotBlank @Size(max=200) String refreshToken){}
 public record LogoutRequest(@Size(max=200) String refreshToken){}
 /** {@code token} is the short-lived access token (name kept for existing API clients). */
 public record AuthResponse(String token,String tokenType,UserDto user,String refreshToken,long expiresInSeconds){}
 private static final Duration LOGIN_WINDOW=Duration.ofMinutes(15);
 private final UserRepository users;private final PasswordEncoder encoder;private final JwtService jwt;private final AuthCookies cookies;
 private final RefreshTokenService refreshTokens;private final SessionService sessions;private final RateLimitService limits;private final RoleService roles;
 public AuthController(UserRepository users,PasswordEncoder encoder,JwtService jwt,AuthCookies cookies,RefreshTokenService refreshTokens,SessionService sessions,RateLimitService limits,RoleService roles){
  this.users=users;this.encoder=encoder;this.jwt=jwt;this.cookies=cookies;this.refreshTokens=refreshTokens;this.sessions=sessions;this.limits=limits;this.roles=roles;
 }
 private AuthResponse issue(AppUser u,String refreshToken,HttpServletResponse res){
  String access=jwt.generateAccess(u.getEmail(),u.getId(),u.getTokenVersion());
  cookies.write(res,access); // no-op unless rollback cookie mode is enabled
  return new AuthResponse(access,"Bearer",UserDto.from(u),refreshToken,jwt.getExpirationMs()/1000);
 }
 @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
 public AuthResponse register(@Valid @RequestBody RegisterRequest r,HttpServletRequest req,HttpServletResponse res){
  limits.require("register-ip:"+req.getRemoteAddr(),10,Duration.ofHours(1));
  if(users.existsByEmailIgnoreCase(r.email()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Email is already registered");
  if(users.existsByUsernameIgnoreCase(r.username()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Username is already taken");
  AppUser u=new AppUser();u.setUsername(r.username().trim());u.setDisplayName(r.displayName().trim());u.setEmail(r.email().trim().toLowerCase());u.setPasswordHash(encoder.encode(r.password()));
  u.setRole(roles.initialRoleFor(u.getEmail()));
  u=users.save(u);return issue(u,refreshTokens.issue(u.getId()),res);
 }
 @PostMapping("/login")
 public AuthResponse login(@Valid @RequestBody LoginRequest r,HttpServletRequest req,HttpServletResponse res){
  String ip=req.getRemoteAddr();String email=r.email().trim().toLowerCase();String acctKey="login-acct:"+email+"|"+ip;
  limits.require("login-ip:"+ip,30,LOGIN_WINDOW);   // one address cannot spray many accounts
  limits.require(acctKey,5,LOGIN_WINDOW);            // one account cannot be guessed from one address
  AppUser u=users.findByEmailIgnoreCase(email).filter(x->encoder.matches(r.password(),x.getPasswordHash())&&x.isActive()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid email or password"));
  limits.reset(acctKey);
  return issue(u,refreshTokens.issue(u.getId()),res);
 }
 /** Exchanges a refresh token for a new access token AND a new refresh token (rotation). The old one stops working. */
 @PostMapping("/refresh")
 public AuthResponse refresh(@Valid @RequestBody RefreshRequest r,HttpServletRequest req,HttpServletResponse res){
  limits.require("refresh-ip:"+req.getRemoteAddr(),60,Duration.ofMinutes(1));
  var rotation=refreshTokens.rotate(r.refreshToken()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Session expired. Please sign in again."));
  AppUser u=users.findById(rotation.userId()).filter(AppUser::isActive).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Session expired. Please sign in again."));
  return issue(u,rotation.newToken(),res);
 }
 /** Revokes the presented refresh token's family. Always 200 so it can be called safely when already signed out. */
 @PostMapping("/logout")
 public Map<String,Object> logout(@Valid @RequestBody(required=false) LogoutRequest r,HttpServletResponse res){
  if(r!=null)refreshTokens.revokeFamilyOf(r.refreshToken());
  cookies.clear(res);return Map.of("loggedOut",true);
 }
 /** Signs the user out everywhere: every access token and refresh token issued so far stops working. */
 @PostMapping("/logout-all")
 public Map<String,Object> logoutAll(Authentication a,HttpServletResponse res){
  AppUser u=users.findByEmailIgnoreCase(a.getName()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please sign in"));
  sessions.revokeAllSessions(u,u.getId(),"user requested sign-out everywhere");
  cookies.clear(res);return Map.of("loggedOutEverywhere",true);
 }
}

package com.vibesphere.api.auth;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.Optional;
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
 private final JwtService jwt; private final UserRepository users; private final AuthCookies cookies; private final boolean acceptLegacy;
 public JwtAuthFilter(JwtService jwt,UserRepository users,AuthCookies cookies,@Value("${app.auth.accept-legacy-tokens:true}") boolean acceptLegacy){this.jwt=jwt;this.users=users;this.cookies=cookies;this.acceptLegacy=acceptLegacy;}
 private static boolean isSafeMethod(String m){return "GET".equals(m)||"HEAD".equals(m)||"OPTIONS".equals(m);}
 /** A token is only honoured if its token-version matches the user's current one (revocation). Legacy tokens (no claim) pass only while the version is still 0. */
 static boolean versionAccepted(Integer claim,int current,boolean acceptLegacy){return claim==null?(acceptLegacy&&current==0):claim==current;}
 @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws ServletException,IOException{
  String h=req.getHeader("Authorization");
  String token=null;
  if(h!=null&&h.startsWith("Bearer ")){token=h.substring(7);}
  else if(cookies.isEnabled()){
   // Rollback mode only: cookie-authenticated writes must carry X-Requested-With (CSRF defence in depth).
   token=cookies.read(req);
   if(token!=null&&!isSafeMethod(req.getMethod())&&req.getHeader("X-Requested-With")==null)token=null;
  }
  if(token!=null&&SecurityContextHolder.getContext().getAuthentication()==null){
   try{
    if(jwt.isValid(token)){
     Optional<AppUser> u=users.findByEmailIgnoreCase(jwt.extractSubject(token)).filter(AppUser::isActive);
     if(u.isPresent()&&versionAccepted(jwt.extractTokenVersion(token),u.get().getTokenVersion(),acceptLegacy)){
      var authorities=u.get().getRole().authorities().stream().map(SimpleGrantedAuthority::new).toList();
      SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u.get().getEmail(),null,authorities));
     }
    }
   }catch(Exception ignored){}
  }
  chain.doFilter(req,res);
 }
}

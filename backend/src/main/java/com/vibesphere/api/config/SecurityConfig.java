package com.vibesphere.api.config;
import com.vibesphere.api.auth.JwtAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;
@Configuration
public class SecurityConfig {
 /** Mutating routes that need at least CONTRIBUTOR. VIEWER stays read-only (it can still like, follow, report). */
 private static final String[] CONTENT_WRITE_PATHS={"/posts/**","/stories/**","/uploads/**","/life/**","/worlds/**","/hm/**","/earth/**"};
 @Bean SecurityFilterChain filterChain(HttpSecurity http,JwtAuthFilter jwtFilter)throws Exception{
  return http.csrf(csrf->csrf.disable()).cors(Customizer.withDefaults()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .exceptionHandling(e->e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
   .authorizeHttpRequests(a->{
     a.requestMatchers("/health").permitAll();
     a.requestMatchers("/auth/logout-all").authenticated();
     a.requestMatchers("/auth/**").permitAll();
     // Upload reads are public only for public content; UploadController decides per file (and may require a bearer token).
     a.requestMatchers(HttpMethod.GET,"/posts","/uploads/**").permitAll();
     a.requestMatchers("/admin/**").hasRole("ADMIN");
     a.requestMatchers("/moderation/**").hasRole("MODERATOR");
     a.requestMatchers(HttpMethod.POST,"/posts/*/like").authenticated();
     for(HttpMethod m:List.of(HttpMethod.POST,HttpMethod.PUT,HttpMethod.PATCH,HttpMethod.DELETE))a.requestMatchers(m,CONTENT_WRITE_PATHS).hasRole("CONTRIBUTOR");
     a.anyRequest().authenticated();
   })
   .httpBasic(b->b.disable()).formLogin(f->f.disable()).addFilterBefore(jwtFilter,UsernamePasswordAuthenticationFilter.class).build();
 }
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
 @Bean CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins:http://localhost:5173}") String origins,@Value("${app.auth.cookie-enabled:false}") boolean cookieMode){
  CorsConfiguration c=new CorsConfiguration();c.setAllowedOriginPatterns(Arrays.stream(origins.split(",")).map(String::trim).filter(o->!o.isEmpty()).toList());
  c.setAllowedMethods(Arrays.asList("GET","POST","PUT","PATCH","DELETE","OPTIONS"));c.setAllowedHeaders(Arrays.asList("Authorization","Content-Type","Accept","X-Requested-With"));
  c.setExposedHeaders(List.of("Retry-After"));
  c.setAllowCredentials(cookieMode); // bearer tokens need no credentials mode; only the rollback cookie mode does. Origins are an explicit allow-list, never "*".
  UrlBasedCorsConfigurationSource s=new UrlBasedCorsConfigurationSource();s.registerCorsConfiguration("/**",c);return s;
 }
}

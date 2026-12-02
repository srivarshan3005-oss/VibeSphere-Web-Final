package com.vibesphere.api.auth;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
@Service
public class JwtService {
 private final SecretKey key; private final long expirationMs;
 public JwtService(@Value("${app.jwt.secret}") String secret,@Value("${app.jwt.expiration-ms}") long expirationMs){
  if(secret==null||secret.getBytes(StandardCharsets.UTF_8).length<32) throw new IllegalArgumentException("JWT_SECRET must be set to a random value of at least 32 bytes (see README)");
  this.key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));this.expirationMs=expirationMs;
 }
 /** Legacy token without a token-version claim (the pre-Milestone-1 format). Kept for API compatibility and tests. */
 public String generate(String email){Date now=new Date();return Jwts.builder().subject(email).issuedAt(now).expiration(new Date(now.getTime()+expirationMs)).signWith(key).compact();}
 /** Short-lived access token. {@code tv} lets the server revoke every token of a user by bumping users.token_version. */
 public String generateAccess(String email,long userId,int tokenVersion){Date now=new Date();return Jwts.builder().subject(email).claim("uid",userId).claim("tv",tokenVersion).claim("typ","access").issuedAt(now).expiration(new Date(now.getTime()+expirationMs)).signWith(key).compact();}
 public String extractSubject(String token){return claims(token).getSubject();}
 /** The token-version claim, or null for legacy tokens that do not carry one. */
 public Integer extractTokenVersion(String token){Object v=claims(token).get("tv");return v instanceof Number n?Integer.valueOf(n.intValue()):null;}
 public long getExpirationMs(){return expirationMs;}
 public boolean isValid(String token){try{return claims(token).getExpiration().after(new Date());}catch(Exception e){return false;}}
 private Claims claims(String token){return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();}
}

package com.vibesphere.api.user;
import com.vibesphere.api.security.Role;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.time.Instant;
@Entity @Table(name="users",indexes=@Index(name="idx_users_avatar_url",columnList="avatar_url"))
public class AppUser {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,unique=true,length=30) private String username;
 @Column(nullable=false,unique=true,length=254) private String email;
 @Column(nullable=false,length=100) private String passwordHash;
 @Column(nullable=false,length=80) private String displayName;
 @Column(length=300) private String bio;
 @Column(length=2048) private String avatarUrl;
 @Column(nullable=false) private boolean isPrivate=false;
 @Column(nullable=false) private boolean isActive=true;
 @Column(nullable=false,updatable=false) private Instant createdAt=Instant.now();
 /** Platform role. Existing users default to CONTRIBUTOR so nobody loses what they could already do. */
 @ColumnDefault("'CONTRIBUTOR'") @Column(name="user_role",nullable=false,length=20) private String role="CONTRIBUTOR";
 /** Bumped to invalidate every outstanding access token of this user at once. */
 @ColumnDefault("0") @Column(name="token_version",nullable=false) private int tokenVersion=0;
 public AppUser(){}
 public Long getId(){return id;} public String getUsername(){return username;} public void setUsername(String v){username=v;}
 public String getEmail(){return email;} public void setEmail(String v){email=v;}
 public String getPasswordHash(){return passwordHash;} public void setPasswordHash(String v){passwordHash=v;}
 public String getDisplayName(){return displayName;} public void setDisplayName(String v){displayName=v;}
 public String getBio(){return bio;} public void setBio(String v){bio=v;}
 public String getAvatarUrl(){return avatarUrl;} public void setAvatarUrl(String v){avatarUrl=v;}
 public boolean isPrivate(){return isPrivate;} public void setPrivate(boolean v){isPrivate=v;}
 public boolean isActive(){return isActive;} public void setActive(boolean v){isActive=v;}
 public Instant getCreatedAt(){return createdAt;}
 public Role getRole(){return Role.parse(role,Role.CONTRIBUTOR);} public void setRole(Role r){role=r.name();}
 public int getTokenVersion(){return tokenVersion;} public void setTokenVersion(int v){tokenVersion=v;}
}

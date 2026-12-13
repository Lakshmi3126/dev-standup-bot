package com.example.standupbot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="blocker_history", indexes=@Index(name="idx_blocker_history_blocker", columnList="blocker_id, occurred_at"))
public class BlockerHistory {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="blocker_id", nullable=false) private Long blockerId;
 @Column(nullable=false) private String eventType;
 @Column(name="actor_member_id") private Long actorMemberId;
 @Column(name="previous_value", columnDefinition="TEXT") private String previousValue;
 @Column(name="new_value", columnDefinition="TEXT") private String newValue;
 @Column(name="occurred_at", nullable=false) private Instant occurredAt;
 public Long getId(){return id;} public Long getBlockerId(){return blockerId;} public void setBlockerId(Long v){blockerId=v;} public String getEventType(){return eventType;} public void setEventType(String v){eventType=v;} public Long getActorMemberId(){return actorMemberId;} public void setActorMemberId(Long v){actorMemberId=v;} public String getPreviousValue(){return previousValue;} public void setPreviousValue(String v){previousValue=v;} public String getNewValue(){return newValue;} public void setNewValue(String v){newValue=v;} public Instant getOccurredAt(){return occurredAt;} public void setOccurredAt(Instant v){occurredAt=v;}
}

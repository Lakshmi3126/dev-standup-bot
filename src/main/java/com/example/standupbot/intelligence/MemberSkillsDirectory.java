package com.example.standupbot.intelligence;
import java.util.*;
/** Adapter boundary for Keerthi's member skills API. */
public interface MemberSkillsDirectory { List<MemberSkills> listTeamMembers(Long teamId); record MemberSkills(Long memberId,String name,List<String> skills,Integer openBlockerCount){} }

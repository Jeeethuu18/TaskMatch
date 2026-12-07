package com.taskmatch.task.dto;

public class BlockingSkillDto {

    private Long skillId;
    private String skillName;
    private int requiredProficiency;
    private SkillCoverageStatus blockReason;
    private int highestWorkforceProficiency;

    public BlockingSkillDto() {
    }

    public BlockingSkillDto(Long skillId,
                            String skillName,
                            int requiredProficiency,
                            SkillCoverageStatus blockReason,
                            int highestWorkforceProficiency) {
        this.skillId = skillId;
        this.skillName = skillName;
        this.requiredProficiency = requiredProficiency;
        this.blockReason = blockReason;
        this.highestWorkforceProficiency = highestWorkforceProficiency;
    }

    public Long getSkillId() {
        return skillId;
    }

    public void setSkillId(Long skillId) {
        this.skillId = skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public int getRequiredProficiency() {
        return requiredProficiency;
    }

    public void setRequiredProficiency(int requiredProficiency) {
        this.requiredProficiency = requiredProficiency;
    }

    public SkillCoverageStatus getBlockReason() {
        return blockReason;
    }

    public void setBlockReason(SkillCoverageStatus blockReason) {
        this.blockReason = blockReason;
    }

    public int getHighestWorkforceProficiency() {
        return highestWorkforceProficiency;
    }

    public void setHighestWorkforceProficiency(int highestWorkforceProficiency) {
        this.highestWorkforceProficiency = highestWorkforceProficiency;
    }
}

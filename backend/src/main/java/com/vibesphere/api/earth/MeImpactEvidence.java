package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "me_impact_evidence")
@IdClass(MeImpactEvidence.Key.class)
public class MeImpactEvidence {
    @Id @Column(name = "impact_id") Long impactId;
    @Id @Column(name = "evidence_id") Long evidenceId;

    protected MeImpactEvidence() {}
    public MeImpactEvidence(Long impactId, Long evidenceId) { this.impactId = impactId; this.evidenceId = evidenceId; }

    public static class Key implements Serializable {
        public Long impactId;
        public Long evidenceId;
        public Key() {}
        public Key(Long impactId, Long evidenceId) { this.impactId = impactId; this.evidenceId = evidenceId; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(impactId, k.impactId) && Objects.equals(evidenceId, k.evidenceId); }
        @Override public int hashCode() { return Objects.hash(impactId, evidenceId); }
    }
}

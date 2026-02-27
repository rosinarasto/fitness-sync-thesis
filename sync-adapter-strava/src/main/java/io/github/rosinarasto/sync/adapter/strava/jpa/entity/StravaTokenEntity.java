package io.github.rosinarasto.sync.adapter.strava.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

/**
 * JPA entity representing strava token.
 */
@Entity
@Table(name = "strava_token")
public class StravaTokenEntity {

    @Id
    @Column(name = "athlete_id", nullable = false)
    private String athleteId;

    @Column(name = "access_token", nullable = false, length = 4096)
    private String accessToken;

    @Column(name = "refresh_token", nullable = false, length = 4096)
    private String refreshToken;

    @Column(name = "access_expiration", nullable = false)
    private Instant accessExpiration;

    protected StravaTokenEntity() {
    }

    public StravaTokenEntity(String athleteId, String accessToken, String refreshToken, Instant accessExpiration) {
        this.athleteId = athleteId;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.accessExpiration = accessExpiration;
    }

    public String getAthleteId() {
        return athleteId;
    }

    public void setAthleteId(String athleteId) {
        this.athleteId = athleteId;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    public Instant getAccessExpiration() {
        return accessExpiration;
    }

    public void setAccessExpiration(Instant accessExpiration) {
        this.accessExpiration = accessExpiration;
    }

    @Override
    public String toString() {
        return "StravaTokenEntity{" +
                "athleteId=" + athleteId +
                ", accessToken='" + accessToken + '\'' +
                ", refreshToken='" + refreshToken + '\'' +
                ", accessExpiration=" + accessExpiration +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        StravaTokenEntity that = (StravaTokenEntity) o;
        return Objects.equals(athleteId, that.athleteId) &&
                Objects.equals(accessToken, that.accessToken) &&
                Objects.equals(refreshToken, that.refreshToken) &&
                Objects.equals(accessExpiration, that.accessExpiration);
    }

    @Override
    public int hashCode() {
        return Objects.hash(athleteId, accessToken, refreshToken, accessExpiration);
    }
}

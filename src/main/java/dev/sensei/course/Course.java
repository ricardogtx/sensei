package dev.sensei.course;

import jakarta.persistence.*;

/**
 * @author ricardogtx
 */
@Entity
public class Course {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String slug;
    private String name;
    private String description;
    private String teacherSkill;
    private int position;
    private boolean active = true;

    protected Course() {
    }

    public Course(String slug, String name, String description, String teacherSkill, int position) {
        this.slug = slug;
        this.name = name;
        this.description = description;
        this.teacherSkill = teacherSkill;
        this.position = position;
    }

    public void update(String name, String description, String teacherSkill, int position) {
        this.name = name;
        this.description = description;
        this.teacherSkill = teacherSkill;
        this.position = position;
    }

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getTeacherSkill() { return teacherSkill; }
    public int getPosition() { return position; }
    public boolean isActive() { return active; }
}

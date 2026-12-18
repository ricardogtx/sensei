package dev.sensei.web;

import dev.sensei.course.Course;
import dev.sensei.course.CourseRepository;
import java.util.List;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Courses listed in the sidebar of every page.
 *
 * @author ricardogtx
 */
@ControllerAdvice
public class NavigationAdvice {

    private final CourseRepository courses;

    public NavigationAdvice(CourseRepository courses) {
        this.courses = courses;
    }

    @ModelAttribute("currentPath")
    public String currentPath(jakarta.servlet.http.HttpServletRequest request) {
        return request.getRequestURI();
    }

    @ModelAttribute("navCourses")
    public List<Course> navCourses() {
        return courses.findByActiveTrueOrderByPositionAsc();
    }
}

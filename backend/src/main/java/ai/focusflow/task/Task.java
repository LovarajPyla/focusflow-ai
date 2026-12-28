package ai.focusflow.task;
import jakarta.persistence.*;
import java.time.*;
@Entity @Table(name="tasks")
public class Task {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private String id;
 @Column(nullable=false,length=180) private String title;
 @Column(length=2000) private String description;
 @Enumerated(EnumType.STRING) private Priority priority=Priority.MEDIUM;
 @Enumerated(EnumType.STRING) private TaskStatus status=TaskStatus.TODO;
 private LocalDate dueDate; private Integer estimatedMinutes=25; private Instant createdAt=Instant.now();
 protected Task() {}
 public Task(String title,String description,Priority priority,LocalDate dueDate,Integer estimatedMinutes){this.title=title;this.description=description;this.priority=priority;this.dueDate=dueDate;this.estimatedMinutes=estimatedMinutes;}
 public String getId(){return id;} public String getTitle(){return title;} public String getDescription(){return description;} public Priority getPriority(){return priority;} public TaskStatus getStatus(){return status;} public LocalDate getDueDate(){return dueDate;} public Integer getEstimatedMinutes(){return estimatedMinutes;} public Instant getCreatedAt(){return createdAt;} public void setStatus(TaskStatus s){status=s;}
}

package com.skillsift.service;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class VerifiedCatalogProvider {

    public record CatalogCourse(
            String videoId,
            String title,
            String channelTitle,
            long views,
            long durationSeconds,
            String thumbnailUrl,
            String category,
            String level,
            String language,
            String prerequisites,
            List<String> tags,
            List<String> nextVideoIds
    ) {}

    private static final List<CatalogCourse> CATALOG = List.of(
            new CatalogCourse(
                    "rfscVS0vtbw",
                    "Python Full Course for Beginners [2026 Tutorial]",
                    "freeCodeCamp.org",
                    49200000L,
                    16012L,
                    "https://images.unsplash.com/photo-1526379095098-d400fd0bf935?w=640&q=80",
                    "languages",
                    "Beginner",
                    "English",
                    "None — suitable for first-time programmers",
                    List.of("python", "programming", "oop", "basics", "placements", "exams"),
                    List.of("i_LwzRVP7bg", "CBYHwZcbD-s")
            ),
            new CatalogCourse(
                    "eIrMbAQSU34",
                    "Java Full Course for Beginners [2026 Complete Roadmap]",
                    "Programming with Mosh",
                    14200000L,
                    9100L,
                    "https://images.unsplash.com/photo-1517694712202-14dd9538aa97?w=640&q=80",
                    "languages",
                    "Beginner",
                    "English",
                    "None — covers core syntax and OOP",
                    List.of("java", "oop", "backend", "exams", "placements"),
                    List.of("8hly31xKli0", "ulprqHHWlng")
            ),
            new CatalogCourse(
                    "vLnPwxZdW4Y",
                    "C++ Tutorial for Beginners - Full Course (from Basics to STL)",
                    "freeCodeCamp.org",
                    11500000L,
                    14700L,
                    "https://images.unsplash.com/photo-1555066931-4365d14bab8c?w=640&q=80",
                    "languages",
                    "Beginner",
                    "English",
                    "None — covers pointers and STL foundations",
                    List.of("c++", "cpp", "stl", "competitive programming", "exams"),
                    List.of("RBSGKlAvoiM")
            ),
            new CatalogCourse(
                    "W6NZfCO5SIk",
                    "JavaScript Tutorial for Beginners: Complete Modern JS Course",
                    "Programming with Mosh",
                    18000000L,
                    2400L,
                    "https://images.unsplash.com/photo-1579468118864-1b9ea3c0db4a?w=640&q=80",
                    "languages",
                    "Beginner",
                    "English",
                    "Basic HTML/CSS familiarity",
                    List.of("javascript", "js", "frontend", "web", "quick"),
                    List.of("SqcY0GlETPk")
            ),
            new CatalogCourse(
                    "CBYHwZcbD-s",
                    "Data Structures and Algorithms Full Course",
                    "Bro Code",
                    3070000L,
                    14415L,
                    "https://images.unsplash.com/photo-1516116211227-bbc13c744ef5?w=640&q=80",
                    "dsa",
                    "Beginner",
                    "English",
                    "Basic programming in Python, Java, or C++",
                    List.of("dsa", "algorithms", "data structures", "big-o", "placements", "exams"),
                    List.of("RBSGKlAvoiM", "8hly31xKli0")
            ),
            new CatalogCourse(
                    "RBSGKlAvoiM",
                    "Data Structures Easy to Advanced Course - Full Tutorial from a Google Engineer",
                    "freeCodeCamp.org",
                    7490000L,
                    28997L,
                    "https://images.unsplash.com/photo-1509228468518-180dd4864904?w=640&q=80",
                    "dsa",
                    "Intermediate",
                    "English",
                    "Arrays, recursion, and basic OOP",
                    List.of("dsa", "algorithms", "trees", "graphs", "dp", "placements"),
                    List.of("8hly31xKli0")
            ),
            new CatalogCourse(
                    "8hly31xKli0",
                    "Data Structures & Algorithms in Java - Full Interview Course",
                    "NeetCode",
                    1850000L,
                    28800L,
                    "https://images.unsplash.com/photo-1515879218367-8466d910aaa4?w=640&q=80",
                    "dsa",
                    "Intermediate",
                    "English",
                    "Core Java and foundational data structures",
                    List.of("dsa", "java", "leetcode", "interviews", "placements"),
                    List.of("ulprqHHWlng")
            ),
            new CatalogCourse(
                    "i_LwzRVP7bg",
                    "Machine Learning for Everybody – Full Course",
                    "freeCodeCamp.org",
                    3200000L,
                    14100L,
                    "https://images.unsplash.com/photo-1620712943543-bcc4688e7485?w=640&q=80",
                    "ai",
                    "Beginner",
                    "English",
                    "Basic Python syntax and high-school algebra",
                    List.of("ai", "ml", "machine learning", "python", "scikit-learn", "projects"),
                    List.of("aircAruvnKk", "kCc8FmEb1nY")
            ),
            new CatalogCourse(
                    "aircAruvnKk",
                    "Neural Networks from Scratch - Deep Learning Full Course",
                    "3Blue1Brown",
                    12500000L,
                    7200L,
                    "https://images.unsplash.com/photo-1677442136019-21780efad99a?w=640&q=80",
                    "ai",
                    "Intermediate",
                    "English",
                    "Linear algebra, basic calculus (chain rule), and Python",
                    List.of("ai", "deep learning", "neural networks", "math", "exams", "projects"),
                    List.of("kCc8FmEb1nY")
            ),
            new CatalogCourse(
                    "kCc8FmEb1nY",
                    "Build Generative AI & Large Language Model Apps with LangChain",
                    "freeCodeCamp.org",
                    1450000L,
                    18000L,
                    "https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?w=640&q=80",
                    "ai",
                    "Advanced",
                    "English",
                    "Python, REST APIs, and basic neural network concepts",
                    List.of("ai", "llm", "genai", "rag", "langchain", "projects"),
                    List.of()
            ),
            new CatalogCourse(
                    "SqcY0GlETPk",
                    "Full Stack Web Development with React & Node.js",
                    "Traversy Media",
                    2400000L,
                    19800L,
                    "https://images.unsplash.com/photo-1633356122544-f134324a6cee?w=640&q=80",
                    "web",
                    "Beginner",
                    "English",
                    "JavaScript ES6 fundamentals and HTML/CSS",
                    List.of("react", "node", "fullstack", "web", "javascript", "projects", "capstone"),
                    List.of("ulprqHHWlng")
            ),
            new CatalogCourse(
                    "ulprqHHWlng",
                    "Spring Boot 3 & Microservices Architecture Deep Dive",
                    "Amigoscode",
                    1250000L,
                    21600L,
                    "https://images.unsplash.com/photo-1555949963-ff9fe0c870eb?w=640&q=80",
                    "web",
                    "Advanced",
                    "English",
                    "Core Java, SQL, and HTTP/REST API fundamentals",
                    List.of("spring boot", "java", "microservices", "backend", "docker", "projects", "placements"),
                    List.of("3c-iBn73dDE")
            ),
            new CatalogCourse(
                    "kUMe1FH4CHE",
                    "AWS Cloud Practitioner Certified Masterclass",
                    "Stephane Maarek",
                    1100000L,
                    14400L,
                    "https://images.unsplash.com/photo-1451187580459-43490279c0fa?w=640&q=80",
                    "cloud",
                    "Beginner",
                    "English",
                    "Basic networking and web application concepts",
                    List.of("aws", "cloud", "devops", "certification", "placements"),
                    List.of("3c-iBn73dDE")
            ),
            new CatalogCourse(
                    "3c-iBn73dDE",
                    "Docker & Kubernetes Full Course for College Engineers",
                    "TechWorld with Nana",
                    3900000L,
                    12600L,
                    "https://images.unsplash.com/photo-1607799279861-4dd421887fb3?w=640&q=80",
                    "cloud",
                    "Intermediate",
                    "English",
                    "Linux CLI basics and deploying a web backend",
                    List.of("docker", "kubernetes", "cloud", "devops", "systems", "projects"),
                    List.of()
            )
    );

    public List<CatalogCourse> getAll() {
        return CATALOG;
    }
}

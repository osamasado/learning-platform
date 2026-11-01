import { Link } from "react-router-dom";

export function HomePage() {
  return (
    <section className="hero">
      <h1>Learn a language with a real teacher, on your schedule</h1>
      <p>
        Live, small-group and private lessons in Arabic, English, and German &mdash; taught by teachers
        who make each lesson count.
      </p>
      <div className="hero-actions">
        <Link to="/trial" className="button button--primary">
          Book a free trial lesson
        </Link>
        <Link to="/courses" className="button button--secondary">
          Browse courses
        </Link>
      </div>
    </section>
  );
}

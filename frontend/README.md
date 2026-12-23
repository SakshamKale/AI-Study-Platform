This is a [Next.js](https://nextjs.org) project bootstrapped with [`create-next-app`](https://nextjs.org/docs/app/api-reference/cli/create-next-app).

## Getting Started

First, run the development server:

```bash
npm run dev
# or
yarn dev
# or
pnpm dev
# or
bun dev
```

Open [http://localhost:3000](http://localhost:3000) with your browser to see the result.

You can start editing the page by modifying `app/page.tsx`. The page auto-updates as you edit the file.

This project uses [`next/font`](https://nextjs.org/docs/app/building-your-application/optimizing/fonts) to automatically optimize and load [Geist](https://vercel.com/font), a new font family for Vercel.

## AI Study Platform frontend

- Register and log in; the JWT is kept in `sessionStorage` for the current browser tab.
- Manage topics grouped by subject, including subject rename and topic importance.
- Generate, view, edit, and delete structured study notes, including Gemini-generated notes.
- Use the topic page's Notes, Quizzes, and Flashcards tabs. Create or generate quizzes and cards, take quizzes with server-scored results and attempt history, and rate flashcard reviews with review history.
- Upload a syllabus PDF, review Gemini's unit/practical topic suggestions, and approve topics to save them. If suggestion generation fails after upload, retry using the saved document without uploading again; the retry state lasts for the browser tab session.
- Start the Spring Boot backend on port `8080`, then run `npm run dev` here and open `http://localhost:3000`.
- `/backend-api/*` is forwarded by Next.js to `http://localhost:8080/api/*` for local development.

Frontend checks currently available are `npm run lint` and `npm run build`. There is no automated frontend test suite yet. See `../project-context/CURRENT_STATUS.md` for current phase status and known verification gaps.

For production, we will replace browser-accessible token storage with secure HttpOnly cookies and CSRF protection.

## Learn More

To learn more about Next.js, take a look at the following resources:

- [Next.js Documentation](https://nextjs.org/docs) - learn about Next.js features and API.
- [Learn Next.js](https://nextjs.org/learn) - an interactive Next.js tutorial.

You can check out [the Next.js GitHub repository](https://github.com/vercel/next.js) - your feedback and contributions are welcome!

## Deploy on Vercel

The easiest way to deploy your Next.js app is to use the [Vercel Platform](https://vercel.com/new?utm_medium=default-template&filter=next.js&utm_source=create-next-app&utm_campaign=create-next-app-readme) from the creators of Next.js.

Check out our [Next.js deployment documentation](https://nextjs.org/docs/app/building-your-application/deploying) for more details.

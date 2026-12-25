import { NextRequest, NextResponse } from "next/server";

const SESSION_COOKIE = "formation_session";

export function proxy(request: NextRequest) {
  // The backend verifies the JWT; this presence check only avoids rendering
  // private pages when the browser clearly has no session cookie.
  if (request.cookies.get(SESSION_COOKIE)?.value) {
    return NextResponse.next();
  }

  return NextResponse.redirect(new URL("/login", request.url));
}

export const config = {
  matcher: ["/((?!(?:login|register)$|_next/static|_next/image|favicon.ico).*)"],
};

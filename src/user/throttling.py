from rest_framework.response import Response
from rest_framework.throttling import UserRateThrottle


class LoginThrottle(UserRateThrottle):
    scope = "login"
    rate = "20/minute"  # Specify the desired rate limit per hour

    def throttle_response(self, request, exception):
        message = "You have exceeded the maximum attempts."
        response = Response(message, status=429)
        response["Retry-After"] = 60
        return response


class ForgetPasswordThrottle(UserRateThrottle):
    scope = "password_reset_request"
    rate = "5/hour"

    def throttle_response(self, request, exception):
        message = "You have exceeded the maximum attempts."
        response = Response(message, status=429)
        response["Retry-After"] = 60
        return response


class PasswordResetAttemptThrottle(UserRateThrottle):
    scope = "password_reset_attempt"
    rate = "10/minute"

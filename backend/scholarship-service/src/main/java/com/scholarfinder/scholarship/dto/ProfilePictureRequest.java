package com.scholarfinder.scholarship.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfilePictureRequest {

    @Size(max = 3000000, message = "Profile picture is too large")
    @Pattern(regexp = "^$|^(https?://|data:image/(png|jpe?g|webp);base64,)[\\s\\S]*$", message = "Profile picture must be an image or an http(s) link")
    private String profilePictureUrl;
}

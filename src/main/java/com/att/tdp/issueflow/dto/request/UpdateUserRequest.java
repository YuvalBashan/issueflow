package com.att.tdp.issueflow.dto.request;

import com.att.tdp.issueflow.entity.enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// All fields are optional — only non-null fields are applied during update (partial update pattern)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserRequest {

    private String fullName;
    private UserRole role;
}

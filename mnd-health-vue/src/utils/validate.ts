// verify if the string is empty.
export function stringIsEmpty(str: string): boolean {
    return str == null || str.trim().length === 0;
}

// verify if the email is valid.
export function isEmail(email: string): boolean {
    return /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/.test(email);
}

// verify if the phone is valid.
export function isPhone(phone: string): boolean {
    return /^1[3-9]\d{9}$/.test(phone);
}

// verify if the url is valid.
export function isUrl(url: string): boolean {
    try {
        new URL(url);
        return true;
    } catch (error) {
        return false;
    }
}

// verify if the username is valid. (only numbers and letters, 1-20 characters)
export function isUsername(username: string): boolean {
    return /^[a-zA-Z0-9]{1,20}$/.test(username);
}

// verify if the password is valid. (only numbers and letters,6-20 characters)
export function isPassword(password: string): boolean {
    return /^[a-zA-Z0-9]+$/.test(password);
}

// verify if the code is valid. (only numbers, 6 digits)
export function isCode(code: string): boolean {
    return /^[0-9]{6}$/.test(code);
}
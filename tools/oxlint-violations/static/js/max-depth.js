export function fourLevels(values) {
    let result = 0;
    for (const value of values) {
        if (value > 0) {
            while (result < value) {
                if (value > 1) result += value;
            }
        }
    }
    return result;
}

package com.jublaut.tinderbot;

public class UserInfo {
    public String name;
    public String sex;
    public String age;
    public String city;
    public String occupation;
    public String hobby;
    public String handsome;   // attractiveness, 1-10
    public String wealth;     // income, wealth
    public String annoys;     // what annoys them in people
    public String goals;      // what they're looking for

    private String fieldToString(String str, String description) {
        if (str != null && !str.isEmpty())
            return description + ": " + str + "\n";
        else
            return "";
    }

    @Override
    public String toString() {
        String result = "";

        result += fieldToString(name, "Name");
        result += fieldToString(sex, "Gender");
        result += fieldToString(age, "Age");
        result += fieldToString(city, "Location");
        result += fieldToString(occupation, "Occupation");
        result += fieldToString(hobby, "Hobbies");
        result += fieldToString(handsome, "Attractiveness (out of 10)");
        result += fieldToString(wealth, "Income");
        result += fieldToString(annoys, "What annoys them in people");
        result += fieldToString(goals, "Looking for");

        return result;
    }
}

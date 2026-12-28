## Compile and run
Use: 

```
javac -d out src/main/java/santa/*.java
java -cp out santa.SantaServer
```

Then open the app at http://localhost:8080** in a browser.

## Walkthrough

For multiple users, open the app in multiple windows/browsers.

1. To join the exchange, type your name and press "Join". If your name is already in the group (you joined earlier), this signs you back in instead.
2. "Group" tab shows everyone who has joined the exchange, plus the "draw names" button.
3. To use the "Wishlist" tab, type a gift you'd like and press "Add". Each item has a "Remove" option to remove from the wishlist. A user
   can change their wishlist any time, even after names are drawn. A gift giver can view their recipient's wishlist in the "My Match" tab.
4. In the "Preferences" tab, choose "I'd like to give to" or "I'd rather not", pick a person,
   and press "Add". Your preferences are listed with PREFER or AVOID tags and a "Remove"
   option. Adding a new preference about someone replaces your old one.
5. When at least two people are in the group, anyone can press "Draw names"
   in the Name draw panel on the Group tab. A message will say how many preferences were satisfied.
   After the draw, the group and preferences cannot be changed.
6. After the draw, the "My Match" shows who you're giving a gift to and their wishlist.
7. "Reset the draw" undoes the draw so the group and preferences can change again.
8. "Leave the group" removes you from the exchange and all preferences that involve you (only before drawing names). "Sign out" brings you back to the home page.

## Changes since the proposal

- Functionality to remove a preference with `POST /removePreference`, so people can take back a preference.
- People can leave the exchange. `removePerson` / `POST /removePerson` is now how a person leaves. It
  also removes every preference that involves them.
- Drawing names has a search limit, so a very large group with potentially conflicting preferences can't take forever to come up with a draw. If the time limit is reached, the draw uses the best valid assignment it found by then.

## AI tools used

Used Claude to generate the code, tests, and comments. Prompted Claude to make sure tests achieve statement, branch, and loop coverage, as well as have an AF and RI for ADTs. The HTTP requests are my own and so is the draw algorithm. 
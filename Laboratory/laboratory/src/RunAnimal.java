import java.util.Scanner;

public class RunAnimal {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.print("\nEnter an animal:");
        String animal = scanner.nextLine();

        if (animal.equalsIgnoreCase("bird")) {
            Bird bird = new Bird();
            bird.eat();
            bird.sleep();
            bird.makeSound();
        } else if (animal.equalsIgnoreCase("cat")) {
            Cat cat = new Cat();
            cat.eat();
            cat.sleep();
            cat.makeSound();
        } else if (animal.equalsIgnoreCase("dog")) {
            Dog dog = new Dog();
            dog.eat();
            dog.sleep();
            dog.makeSound();
        } else {
            System.out.println("\nInvalid animal entered.");
        }

        scanner.close();
    }
}

abstract class Animal {
    public abstract void eat();
    public abstract void sleep();
    public abstract void makeSound();
}

class Bird extends Animal {
    @Override
    public void eat() {
        System.out.println("Bird eats seeds.");
    }

    @Override
    public void sleep() {
        System.out.println("Bird sleeps in nest.");
    }

    @Override
    public void makeSound() {
        System.out.println("Bird chirps.");
    }
}

class Cat extends Animal {
    @Override
    public void eat() {
        System.out.println("Cat eats fish.");
    }

    @Override
    public void sleep() {
        System.out.println("Cat sleeps in bed.");
    }

    @Override
    public void makeSound() {
        System.out.println("Cat meows.");
    }
}

class Dog extends Animal {
    @Override
    public void eat() {
        System.out.println("Dog eats bones.");
    }

    @Override
    public void sleep() {
        System.out.println("Dog sleeps in kennel.");
    }

    @Override
    public void makeSound() {
        System.out.println("Dog barks.");
    }
}
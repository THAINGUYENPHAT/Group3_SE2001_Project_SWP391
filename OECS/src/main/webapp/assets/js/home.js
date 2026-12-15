export function home(signal) {
    document.querySelector(".page-main")?.classList.add("home-main");
    const slider = document.getElementById("homeSlider");
    if (!slider)
        return;

    const slides = slider.querySelectorAll(".slide");
    const dots = slider.querySelectorAll(".slider-dot");
    const prevButton = slider.querySelector(".prev");
    const nextButton = slider.querySelector(".next");

    let currentIndex = 0;
    let timer = null;

    function showSlide(index) {
        currentIndex = (index + slides.length) % slides.length;
        slides.forEach(function (slide, i) {
            slide.classList.toggle("active", i === currentIndex);
        });
        dots.forEach(function (dot, i) {
            dot.classList.toggle("active", i === currentIndex);
        });
    }

    function stopAutoPlay() {
        if (timer !== null) {
            clearInterval(timer);
            timer = null;
        }
    }

    function startAutoPlay() {
        stopAutoPlay();
        timer = setInterval(function () {
            showSlide(currentIndex + 1);
        }, 4000);
    }

    prevButton.addEventListener("click", function () {
        showSlide(currentIndex - 1);
        startAutoPlay();
    });

    nextButton.addEventListener("click", function () {
        showSlide(currentIndex + 1);
        startAutoPlay();
    });

    dots.forEach(function (dot, index) {
        dot.addEventListener("click", function () {
            showSlide(index);
            startAutoPlay();
        });
    });

    slider.addEventListener("mouseenter", stopAutoPlay);
    slider.addEventListener("mouseleave", startAutoPlay);

    showSlide(0);
    startAutoPlay();
    signal.addEventListener("abort", stopAutoPlay, { once: true });
}
